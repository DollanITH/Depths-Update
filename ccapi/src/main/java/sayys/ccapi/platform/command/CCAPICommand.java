package sayys.ccapi.platform.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.density.CompileContext;
import sayys.ccapi.api.density.DensitySampler;
import sayys.ccapi.api.density.SamplerContext;
import sayys.ccapi.api.density.UndergroundDensity;
import sayys.ccapi.api.generation.GeneratorProfile;
import sayys.ccapi.api.generation.GeneratorProfiles;
import sayys.ccapi.api.height.HeightLayoutProviders;
import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.material.MaterialRules;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.core.BedrockFilter;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.biome.CaveBiomeSource;
import sayys.ccapi.platform.biome.ChunkBiomes;
import sayys.ccapi.platform.biome.ColumnBiomes;
import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.density.ClassicSurface;
import sayys.ccapi.platform.density.DensityCarver;
import sayys.ccapi.platform.density.GeneratorSurfaces;
import sayys.ccapi.platform.generation.GenerationMarks;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.mixin.EngineFeature;
import sayys.ccapi.platform.mixin.EngineRequirements;
import sayys.ccapi.platform.policy.PolicyManager;
import sayys.ccapi.platform.registry.Registrations;
import sayys.ccapi.platform.underground.UndergroundManager;

/**
 * Diagnostics for operators: worldgen invariant violations around the sender ({@code scan}),
 * the height of the sender's world ({@code layout}) and the light at a position ({@code light}).
 */
public class CCAPICommand extends CommandBase {
    private static final int DEFAULT_RADIUS = 5;
    private static final int MAX_RADIUS = 16;
    private static final int GAME_MASTER_PERMISSION_LEVEL = 2;
    /** The chunks east of the player the benchmark starts at, so that it generates fresh chunks. */
    private static final int BENCHMARK_CHUNK_OFFSET = 1000;
    private static final int LOCATE_DEFAULT_RADIUS = 2048;
    private static final int LOCATE_MAX_RADIUS = 6400;
    private static final int EXAMPLES_PER_ISSUE = 5;

    private enum Issue {
        UNSUPPORTED_FLUID("unsupported fluid", "source block with air directly below"),
        EXPOSED_FLUID("exposed fluid", "source block with air horizontally adjacent"),
        STRAY_BEDROCK("stray bedrock", "bedrock above the world floor"),
        ORPHAN_LIGHT("orphan light", "block light exceeding every neighbour");

        private final String label;
        private final String detail;

        Issue(String label, String detail) {
            this.label = label;
            this.detail = detail;
        }
    }

    private static final class Report {
        private final Map<Issue, Integer> counts = new EnumMap<>(Issue.class);
        private final Map<Issue, List<BlockPos>> examples = new EnumMap<>(Issue.class);

        void record(Issue issue, int x, int y, int z) {
            counts.merge(issue, 1, Integer::sum);
            List<BlockPos> found = examples.computeIfAbsent(issue, key -> new ArrayList<>());

            if (found.size() < EXAMPLES_PER_ISSUE) {
                found.add(new BlockPos(x, y, z));
            }
        }

        int count(Issue issue) {
            return counts.getOrDefault(issue, 0);
        }

        List<BlockPos> examples(Issue issue) {
            return examples.getOrDefault(issue, Collections.emptyList());
        }
    }

    @Override
    public String getName() {
        return "ccapi";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/ccapi <scan [radius in chunks, 0-"
            + MAX_RADIUS
            + "]|layout|light <x> <y> <z>|biome <x> <y> <z>"
            + "|climate <x> <y> <z>|density <x> <y> <z>|locate <cave biome> [radius]|policy <setting> [y]|generator"
            + "|benchmark [radius in chunks, 1-"
            + GenerationBenchmark.MAX_RADIUS
            + "] [chunk x] [chunk z]>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return GAME_MASTER_PERMISSION_LEVEL;
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(
                args,
                "scan",
                "layout",
                "light",
                "biome",
                "climate",
                "density",
                "locate",
                "policy",
                "generator",
                "benchmark"
            );
        }

        if (("light".equalsIgnoreCase(args[0])
            || "biome".equalsIgnoreCase(args[0])
            || "climate".equalsIgnoreCase(args[0])
            || "density".equalsIgnoreCase(args[0])) && args.length <= 4) {
            return getTabCompletionCoordinate(args, 1, pos);
        }

        if ("policy".equalsIgnoreCase(args[0]) && args.length == 2) {
            return getListOfStringsMatchingLastWord(
                args,
                PolicyKeys.registered().stream().map(CCAPICommand::settingName).sorted().toList()
            );
        }

        if ("locate".equalsIgnoreCase(args[0]) && args.length == 2) {
            return getListOfStringsMatchingLastWord(
                args,
                CaveBiomes.registered(sender.getEntityWorld().provider.getDimension())
                    .stream()
                    .map(entry -> String.valueOf(entry.value().getRegistryName()))
                    .toList()
            );
        }

        return Collections.emptyList();
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) {
            throw new WrongUsageException(getUsage(sender));
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "scan" -> scan(sender, args);
            case "layout" -> layout(sender);
            case "light" -> light(sender, args);
            case "biome" -> biome(sender, args);
            case "climate" -> climate(sender, args);
            case "density" -> density(sender, args);
            case "locate" -> locate(sender, args);
            case "policy" -> policy(sender, args);
            case "generator" -> generator(sender);
            case "benchmark" -> benchmark(server, sender, args);
            default -> throw new WrongUsageException(getUsage(sender));
        }
    }

    /**
     * Times chunk generation on chunks that have never generated, by default 1,000 chunks east of the sender. The chunks
     * it loads stay in the world; meant for test worlds.
     */
    private static void benchmark(MinecraftServer server, ICommandSender sender, String[] args)
        throws CommandException {
        if (args.length != 1 && args.length != 2 && args.length != 4) {
            throw new WrongUsageException(
                "/ccapi benchmark [radius in chunks, 1-" + GenerationBenchmark.MAX_RADIUS + "] [chunk x] [chunk z]"
            );
        }

        if (!(sender.getEntityWorld() instanceof WorldServer world)) {
            throw new CommandException("The benchmark needs a server world");
        }

        int radius = args.length >= 2
            ? parseInt(args[1], 1, GenerationBenchmark.MAX_RADIUS)
            : GenerationBenchmark.DEFAULT_RADIUS;
        int chunkX = args.length == 4
            ? parseInt(args[2])
            : SectionPos.blockToSectionCoord(sender.getPosition().getX()) + BENCHMARK_CHUNK_OFFSET;
        int chunkZ = args.length == 4 ? parseInt(args[3]) : SectionPos.blockToSectionCoord(sender.getPosition().getZ());
        GenerationBenchmark benchmark = new GenerationBenchmark(world, chunkX, chunkZ, radius);
        List<String> lines;

        try {
            // Commands over RCON run on its own thread; generation belongs on the server thread.
            lines = server.callFromMainThread(
                () -> benchmark.isUngenerated() ? benchmark.run().lines() : List.<String>of()
            ).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CommandException("The benchmark was interrupted");
        } catch (ExecutionException e) {
            throw new CommandException("The benchmark failed: " + e.getCause());
        }

        if (lines.isEmpty()) {
            throw new CommandException(
                "Chunks east of chunk "
                    + chunkX
                    + ", "
                    + chunkZ
                    + " have generated already; give another"
                    + " chunk position"
            );
        }

        lines.forEach(line -> sender.sendMessage(new TextComponentString(line)));
    }

    /** A setting as players name it: its path for Caves &amp; Cliffs API's own, {@code namespace:path} for other mods'. */
    private static String settingName(PolicyKey<?> key) {
        return Reference.MOD_ID.equals(key.id().getNamespace()) ? key.id().getPath() : key.id().toString();
    }

    /** Prints a setting's value in the sender's world, at a height for settings with ranges, and where it comes from. */
    private static void policy(ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 2 || args.length > 3) {
            throw new WrongUsageException("/ccapi policy <setting> [y]");
        }

        ResourceLocation id = new ResourceLocation(args[1].contains(":") ? args[1] : Reference.MOD_ID + ":" + args[1]);
        PolicyKey<?> key = PolicyKeys.get(id);

        if (key == null) {
            throw new CommandException("Unknown setting " + args[1] + "; config/ccapi/example.cfg lists them all");
        }

        World world = sender.getEntityWorld();
        Integer y = args.length == 3 ? parseInt(args[2]) : null;
        sender.sendMessage(new TextComponentString(describe(world, key, y)));
    }

    private static <T> String describe(World world, PolicyKey<T> key, @Nullable Integer y) {
        UndergroundPolicy policy = PolicyManager.get(world);
        T value = y == null ? policy.get(key) : policy.get(key, y);
        String source = "its default";

        for (PolicyManager.Layer layer : PolicyManager.layers(world)) {
            Optional<T> whole = layer.values().value(key);
            boolean inRange = y != null && layer.values().ranges(key).stream().anyMatch(range -> range.contains(y));

            if (inRange || whole.isPresent()) {
                source = layer.source(key);
                break;
            }
        }

        String printed = key.type().print(value);
        String where = y == null ? "" : " at y = " + y;
        String heights = key.isRanged() && y == null ? "; it takes height ranges, add a y for one height" : "";

        return String.format(
            "%s%s in dimension %d: %s, from %s%s%s%s",
            settingName(key),
            where,
            world.provider.getDimension(),
            printed.isEmpty() ? "empty" : printed,
            source,
            heights,
            locked(world, key, printed),
            registration(world, key)
        ) + unapplied(key);
    }

    /** For the bedrock settings, that they are not applied where the filter of vanilla's bedrock is unavailable. */
    private static String unapplied(PolicyKey<?> key) {
        boolean bedrock = key == PolicyKeys.BEDROCK_FLOOR_LAYERS
            || key == PolicyKeys.BEDROCK_FLOOR_FLAT
            || key == PolicyKeys.BEDROCK_CEILING_LAYERS
            || key == PolicyKeys.BEDROCK_CEILING_FLAT;

        if (!bedrock || EngineRequirements.isAvailable(EngineFeature.BEDROCK_FILTER)) {
            return "";
        }

        return "; not applied: the Mixins "
            + EngineRequirements.missing(EngineFeature.BEDROCK_FILTER)
            + " do not apply, so vanilla's bedrock stays";
    }

    /**
     * For the settings of a registration, who registered it and where it applies, and whether that includes this
     * dimension; for a material rule also the stage it runs in.
     */
    private static String registration(World world, PolicyKey<?> key) {
        return Registrations.of(key).map(registration -> {
            String here = registration.appliesIn(world) ? "" : "; it does not apply in this dimension";
            String stage = MaterialRules.registered()
                .stream()
                .filter(
                    entry -> entry.id().equals(registration.id())
                        && registration.kind() == Registrations.Kind.MATERIAL_RULE
                )
                .findFirst()
                .map(entry -> "; the rule runs in the stage " + entry.stage().getName())
                .orElse("");

            return "; "
                + registration.kind().singular()
                + " of "
                + registration.owner()
                + " for "
                + registration.scope()
                + here
                + stage;
        }).orElse("");
    }

    /**
     * For the settings a world locks when it is created, what this world was created with: the setting itself only
     * decides new worlds.
     */
    private static String locked(World world, PolicyKey<?> key, String setting) {
        HeightContext height = HeightManager.get(world);
        boolean extended = HeightManager.isExtended(world);
        String actual;

        if (key == PolicyKeys.HEIGHT_EXTENDED) {
            actual = String.valueOf(extended);
        } else if (key == PolicyKeys.MIN_Y) {
            actual = String.valueOf(height.minY());
        } else if (key == PolicyKeys.MAX_Y) {
            actual = String.valueOf(height.minY() + height.height());
        } else if (key == PolicyKeys.LOGICAL_HEIGHT) {
            actual = String.valueOf(height.logicalHeight());
        } else {
            return "";
        }

        if (actual.equals(setting)) {
            return ". This world was created with the same and keeps it";
        }

        return setting.equals("auto")
            ? ". This world was created with " + actual + " and keeps it"
            : ". This world was created with " + actual + " and keeps it; the setting applies to new worlds";
    }

    /** Prints the height context of the sender's world. */
    /**
     * Prints how the world's generator meets extended heights: its profile, its terrain surface estimate, the height
     * provider of its world type, and the generation steps marked on the sender's chunk.
     */
    private static void generator(ICommandSender sender) {
        World world = sender.getEntityWorld();
        String generator = world instanceof WorldServer server && server.getChunkProvider().chunkGenerator != null
            ? server.getChunkProvider().chunkGenerator.getClass().getName()
            : "none";
        GeneratorProfile profile = GeneratorProfiles.of(world);
        String worldType = world.getWorldType().getName();
        Chunk chunk = world.getChunk(sender.getPosition());
        List<String> steps = new ArrayList<>();

        if (GenerationMarks.has(chunk, GenerationMarks.DEPTH_FILL)) {
            steps.add("depth fill");
        }

        if (GenerationMarks.has(chunk, GenerationMarks.FLOOR)) {
            steps.add("floor");
        }

        if (GenerationMarks.has(chunk, GenerationMarks.UNDERGROUND)) {
            steps.add("underground");
        }

        sender.sendMessage(new TextComponentString(String.format("generator %s, world type %s", generator, worldType)));
        sender.sendMessage(
            new TextComponentString(
                profile.equals(GeneratorProfile.NONE)
                    ? "profile: none, completed from outside"
                    : String.format(
                        "profile: fills depth %b, places bedrock %b, runs underground %b, surface %b",
                        profile.fillsDepth(),
                        profile.placesBedrock(),
                        profile.runsUnderground(),
                        profile.hasSurface()
                    )
            )
        );
        sender.sendMessage(new TextComponentString("terrain surface: " + GeneratorSurfaces.describe(world)));
        sender.sendMessage(
            new TextComponentString(
                String.format(
                    "height %s, provider %s",
                    HeightManager.get(world),
                    HeightLayoutProviders.registrant(worldType)
                        .map(mod -> "of " + mod + " for this world type")
                        .orElse("none")
                )
            )
        );
        sender.sendMessage(
            new TextComponentString(
                "steps marked on this chunk: "
                    + (steps.isEmpty() ? "none" : String.join(", ", steps))
                    + " (chunks generated since the server started)"
            )
        );
    }

    private static void layout(ICommandSender sender) {
        World world = sender.getEntityWorld();

        sender.sendMessage(
            new TextComponentString(
                String.format(
                    "dimension %d: %s, extended %b, actual height %d, height %d, 3D biomes %b",
                    world.provider.getDimension(),
                    HeightManager.get(world),
                    HeightManager.isExtended(world),
                    world.getActualHeight(),
                    world.getHeight(),
                    WorldBiomes.isEnabled(world)
                )
            )
        );
    }

    /**
     * Prints the biomes at a position: the stored quart biome, the column's 2D biome and the biome
     * {@code World#getBiome} returns.
     */
    private void biome(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 4) {
            throw new WrongUsageException(getUsage(sender));
        }

        World world = sender.getEntityWorld();
        BlockPos pos = parseBlockPos(sender, args, 1, false);

        if (!world.isBlockLoaded(pos)) {
            sender.sendMessage(
                new TextComponentString(
                    String.format(
                        "%d %d %d (unloaded): lookup %s",
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        biomeName(world.getBiome(pos))
                    )
                )
            );

            return;
        }

        Chunk chunk = world.getChunk(pos);
        Biome quart = ChunkBiomes.getNoiseBiome(
            chunk,
            QuartPos.fromBlock(pos.getX()),
            QuartPos.fromBlock(pos.getY()),
            QuartPos.fromBlock(pos.getZ())
        );
        Biome column = ColumnBiomes.get(
            chunk,
            SectionPos.sectionRelative(pos.getX()),
            SectionPos.sectionRelative(pos.getZ())
        );

        sender.sendMessage(
            new TextComponentString(
                String.format(
                    "%d %d %d: quart %s, column %s, lookup %s",
                    pos.getX(),
                    pos.getY(),
                    pos.getZ(),
                    biomeName(quart),
                    biomeName(column),
                    biomeName(world.getBiome(pos))
                )
            )
        );
    }

    /**
     * Prints the climate of the cave-biome layer at a position and the cave biome it chooses there, with the
     * surface the chunk has now, which may differ from the one its biomes were filled with, for example by trees.
     */
    private void climate(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 4) {
            throw new WrongUsageException(getUsage(sender));
        }

        World world = sender.getEntityWorld();
        BlockPos pos = parseBlockPos(sender, args, 1, false);

        CaveBiomeSource layer = WorldBiomes.caveBiomes(world);

        if (layer == null) {
            sender.sendMessage(new TextComponentString("No cave biomes in dimension " + world.provider.getDimension()));

            return;
        }

        if (!world.isBlockLoaded(pos)) {
            throw new CommandException("The position is not loaded");
        }

        int quartX = QuartPos.fromBlock(pos.getX());
        int quartZ = QuartPos.fromBlock(pos.getZ());
        float surfaceY = CaveBiomeSource.quartSurface(ChunkBiomes.terrain(world.getChunk(pos)), quartX & 3, quartZ & 3);
        CaveBiomeSource.Choice choice = layer.explain(quartX, QuartPos.fromBlock(pos.getY()), quartZ, surfaceY);

        String refused = choice.refusedBySurface() == null
            ? ""
            : " (" + biomeName(choice.refusedBySurface()) + " is nearer, but not under this surface biome)";

        sender.sendMessage(
            new TextComponentString(
                String.format(
                    Locale.ROOT,
                    "%d %d %d: surface %.1f, %s, cave biome %s%s",
                    pos.getX(),
                    pos.getY(),
                    pos.getZ(),
                    surfaceY,
                    choice.target(),
                    biomeName(choice.caveBiome()),
                    refused
                )
            )
        );
    }

    /**
     * Starts a search for the nearest quart of a cave biome around the sender, without generating chunks; it runs a
     * few milliseconds per tick and answers when done, see {@link CaveBiomeSearch}.
     */
    private void locate(ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 2 || args.length > 3) {
            throw new WrongUsageException(getUsage(sender));
        }

        World world = sender.getEntityWorld();
        Biome biome = Biome.REGISTRY.getObject(new ResourceLocation(args[1]));
        int radius = args.length == 3
            ? parseInt(args[2], CaveBiomeSearch.STEP, LOCATE_MAX_RADIUS)
            : LOCATE_DEFAULT_RADIUS;

        if (biome == null) {
            throw new CommandException("Unknown biome " + args[1]);
        }

        CaveBiomeSource layer = WorldBiomes.caveBiomes(world);

        if (layer == null || !layer.places(biome)) {
            sender.sendMessage(
                new TextComponentString(
                    args[1]
                        + " is not placed as a cave biome in dimension "
                        + world.provider.getDimension()
                        + ": not registered there, or switched off"
                )
            );

            return;
        }

        sender.sendMessage(new TextComponentString(CaveBiomeSearch.describe(world, args[1], radius)));
        new CaveBiomeSearch(
            sender,
            args[1],
            layer,
            biome,
            ClassicSurface.of(world),
            CCAPI.getUnderground(world).seaLevel(),
            HeightManager.get(world).minY(),
            sender.getPosition(),
            radius
        ).start();
    }

    /**
     * Prints the value of each density function registered for the sender's dimension at a position, and their
     * combination, with the surface the chunk has now, which may differ from the one it was carved with.
     */
    private void density(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 4) {
            throw new WrongUsageException(getUsage(sender));
        }

        World world = sender.getEntityWorld();
        BlockPos pos = parseBlockPos(sender, args, 1, false);
        DensitySampler combined = DensityCarver.INSTANCE.sampler(world);

        if (combined == null) {
            sender.sendMessage(
                new TextComponentString("No underground density in dimension " + world.provider.getDimension())
            );

            return;
        }

        if (!world.isBlockLoaded(pos)) {
            throw new CommandException("The position is not loaded");
        }

        SamplerContext context = SamplerContext.forChunks(CCAPI.getUnderground(world).seaLevel());
        context.begin(ChunkBiomes.terrain(world.getChunk(pos)));
        CompileContext compile = new CompileContext(world.getSeed());
        StringBuilder message = new StringBuilder(
            String.format(
                Locale.ROOT,
                "%d %d %d: combined %.4f",
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                combined.sample(context, pos.getX(), pos.getY(), pos.getZ())
            )
        );

        for (UndergroundDensity.Entry entry : UndergroundDensity.registered(world)) {
            float value = entry.function().compile(compile).sample(context, pos.getX(), pos.getY(), pos.getZ());
            message.append(String.format(Locale.ROOT, ", %s %.4f", entry.id(), value));
        }

        sender.sendMessage(new TextComponentString(message.toString()));
    }

    private static String biomeName(@Nullable Biome biome) {
        return biome == null ? "-" : String.valueOf(biome.getRegistryName());
    }

    /**
     * Prints the light at a position as the server sees it: stored sky and block light, the combined
     * light, the column's raw heightmap value and the precipitation height.
     */
    private void light(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 4) {
            throw new WrongUsageException(getUsage(sender));
        }

        World world = sender.getEntityWorld();
        BlockPos pos = parseBlockPos(sender, args, 1, false);

        if (!world.isBlockLoaded(pos)) {
            throw new CommandException("The position is not loaded");
        }

        Chunk chunk = world.getChunk(pos);

        sender.sendMessage(
            new TextComponentString(
                String.format(
                    "%d %d %d: sky %d, block %d, combined %d, heightmap %d, precipitation %d",
                    pos.getX(),
                    pos.getY(),
                    pos.getZ(),
                    world.getLightFor(EnumSkyBlock.SKY, pos),
                    world.getLightFor(EnumSkyBlock.BLOCK, pos),
                    world.getLight(pos, false),
                    chunk.getHeightValue(
                        SectionPos.sectionRelative(pos.getX()),
                        SectionPos.sectionRelative(pos.getZ())
                    ),
                    world.getPrecipitationHeight(pos).getY()
                )
            )
        );
    }

    private void scan(ICommandSender sender, String[] args) throws CommandException {
        int radius = args.length > 1 ? parseInt(args[1], 0, MAX_RADIUS) : DEFAULT_RADIUS;
        World world = sender.getEntityWorld();
        HeightContext heightContext = HeightManager.get(world);
        BlockPos origin = sender.getPosition();

        int minY = heightContext.minY();
        int maxY = Math.min(UndergroundManager.get(world).seaLevel(), heightContext.topY() - 1);
        int originChunkX = SectionPos.blockToSectionCoord(origin.getX());
        int originChunkZ = SectionPos.blockToSectionCoord(origin.getZ());

        Report report = new Report();
        long started = System.nanoTime();
        int chunksScanned = 0;

        for (int chunkX = originChunkX - radius; chunkX <= originChunkX + radius; chunkX++) {
            for (int chunkZ = originChunkZ - radius; chunkZ <= originChunkZ + radius; chunkZ++) {
                if (!world.isBlockLoaded(
                    new BlockPos(
                        SectionPos.sectionToBlockCoord(chunkX) + SectionPos.SECTION_HALF_SIZE,
                        minY,
                        SectionPos.sectionToBlockCoord(chunkZ) + SectionPos.SECTION_HALF_SIZE
                    )
                )) {
                    continue;
                }

                scanChunk(world, world.getChunk(chunkX, chunkZ), chunkX, chunkZ, minY, maxY, report);
                chunksScanned++;
            }
        }

        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        long blocks = (long) chunksScanned * ChunkColumns.COUNT * (maxY - minY + 1);

        sender.sendMessage(
            new TextComponentString(
                String.format(
                    "%sCaves & Cliffs API scan%s: %d chunks, Y %d..%d (%,d blocks) in %d ms",
                    TextFormatting.AQUA,
                    TextFormatting.RESET,
                    chunksScanned,
                    minY,
                    maxY,
                    blocks,
                    elapsedMs
                )
            )
        );

        if (chunksScanned == 0) {
            sender.sendMessage(new TextComponentString(TextFormatting.YELLOW + "  no loaded chunks in range"));

            return;
        }

        for (Issue issue : Issue.values()) {
            int count = report.count(issue);
            TextFormatting colour = count == 0 ? TextFormatting.GREEN : TextFormatting.RED;
            StringBuilder line = new StringBuilder(
                String.format("  %s%-18s %5d%s", colour, issue.label, count, TextFormatting.RESET)
            );

            if (count == 0) {
                line.append(TextFormatting.DARK_GRAY).append("  (").append(issue.detail).append(')');
            } else {
                line.append(TextFormatting.GRAY).append("  e.g. ");

                List<BlockPos> examples = report.examples(issue);

                for (int i = 0; i < examples.size(); i++) {
                    BlockPos pos = examples.get(i);

                    if (i > 0) {
                        line.append(", ");
                    }

                    line.append(pos.getX()).append(' ').append(pos.getY()).append(' ').append(pos.getZ());
                }

                if (count > examples.size()) {
                    line.append(String.format(" (+%d more)", count - examples.size()));
                }
            }

            sender.sendMessage(new TextComponentString(line.toString()));
        }
    }

    private void scanChunk(World world, Chunk chunk, int chunkX, int chunkZ, int minY, int maxY, Report report) {
        int baseX = SectionPos.sectionToBlockCoord(chunkX);
        int baseZ = SectionPos.sectionToBlockCoord(chunkZ);
        int bedrockCeiling = minY + BedrockFilter.FLOOR_TOP;
        int fluidCeiling = UndergroundManager.get(world).seaLevel() - 2;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = 0; dx < SectionPos.SECTION_SIZE; dx++) {
            for (int dz = 0; dz < SectionPos.SECTION_SIZE; dz++) {
                int x = baseX + dx;
                int z = baseZ + dz;

                for (int y = minY; y <= maxY; y++) {
                    pos.setPos(x, y, z);

                    IBlockState state = chunk.getBlockState(pos);

                    if (state.getBlock() == Blocks.BEDROCK) {
                        if (y > bedrockCeiling) {
                            report.record(Issue.STRAY_BEDROCK, x, y, z);
                        }

                        continue;
                    }

                    if (y <= fluidCeiling
                        && state.getBlock() instanceof BlockLiquid
                        && state.getValue(BlockLiquid.LEVEL) == 0) {
                        checkFluidSupport(world, pos, x, y, z, minY, report);
                    }

                    checkLight(world, chunk, pos, state, x, y, z, minY, maxY, report);
                }
            }
        }
    }

    private void checkFluidSupport(
        World world,
        BlockPos.MutableBlockPos pos,
        int x,
        int y,
        int z,
        int minY,
        Report report
    ) {
        if (y - 1 >= minY) {
            pos.setPos(x, y - 1, z);

            if (world.isAirBlock(pos)) {
                report.record(Issue.UNSUPPORTED_FLUID, x, y, z);
                pos.setPos(x, y, z);

                return;
            }
        }

        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            pos.setPos(x + facing.getXOffset(), y, z + facing.getZOffset());

            if (world.isBlockLoaded(pos) && world.isAirBlock(pos)) {
                report.record(Issue.EXPOSED_FLUID, x, y, z);
                break;
            }
        }

        pos.setPos(x, y, z);
    }

    private void checkLight(
        World world,
        Chunk chunk,
        BlockPos.MutableBlockPos pos,
        IBlockState state,
        int x,
        int y,
        int z,
        int minY,
        int maxY,
        Report report
    ) {
        int light = chunk.getLightFor(EnumSkyBlock.BLOCK, pos);

        if (light <= 0 || state.getLightValue(world, pos) >= light) {
            return;
        }

        int brightestNeighbour = 0;

        for (EnumFacing facing : EnumFacing.VALUES) {
            int ny = y + facing.getYOffset();

            // A neighbour past the world edge cannot be read, and one past the
            // scanned band may legitimately be the brighter source.
            if (ny < minY || ny > maxY) {
                return;
            }

            pos.setPos(x + facing.getXOffset(), ny, z + facing.getZOffset());

            if (!world.isBlockLoaded(pos)) {
                pos.setPos(x, y, z);

                return;
            }

            brightestNeighbour = Math.max(brightestNeighbour, world.getLightFor(EnumSkyBlock.BLOCK, pos));
        }

        pos.setPos(x, y, z);

        if (light >= brightestNeighbour) {
            report.record(Issue.ORPHAN_LIGHT, x, y, z);
        }
    }
}
