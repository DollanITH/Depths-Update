package sayys.ccapi.platform.devtools;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.oredict.OreDictionary;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.biome.Climate;
import sayys.ccapi.platform.registry.Registrations;

/**
 * A dump of what mods registered, so that two builds can be compared line for line: blocks with every state and its
 * properties, items, the creative tabs' contents in order, ore dictionary entries, crafting and smelting recipes,
 * sound events, biomes, and every registration with Caves &amp; Cliffs API with its owner and scope. Class names are
 * left out, so that moving or renaming classes does not show; the numeric ids of blocks, items and biomes are in, so
 * that a changed registration order does.
 *
 * <p>The file {@code registry/<label>.txt} in the server folder has one section per registry, {@code # <name>}, and
 * one line per entry. A mod id limits the dump to that namespace; without one, every namespace but
 * {@code minecraft}'s is dumped.</p>
 */
final class RegistryDump {
    private static final BlockPos ORIGIN = BlockPos.ORIGIN;

    private RegistryDump() {}

    static int write(MinecraftServer server, String label, @Nullable String modId) throws IOException {
        World world = server.getWorld(0);
        File file = server.getFile("registry/" + label + ".txt");
        File parent = file.getParentFile();

        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Cannot create " + parent);
        }

        Predicate<ResourceLocation> ours = name -> name != null
            && (modId == null ? !"minecraft".equals(name.getNamespace()) : modId.equals(name.getNamespace()));
        List<String> lines = new ArrayList<>();

        blocks(lines, world, ours);
        items(lines, ours);
        creativeTabs(lines, ours);
        oreDictionary(lines, ours);
        recipes(lines, ours);
        smelting(lines, ours);
        sounds(lines, ours);
        biomes(lines, ours);
        ccapi(lines, ours);

        try (PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8)) {
            lines.forEach(out::println);
        }

        return lines.size();
    }

    private static void blocks(List<String> lines, World world, Predicate<ResourceLocation> ours) {
        lines.add("# blocks");

        for (Block block : Block.REGISTRY) {
            if (!ours.test(block.getRegistryName())) {
                continue;
            }

            CreativeTabs tab = block.getCreativeTab();
            lines.add(
                block.getRegistryName()
                    + " id="
                    + Block.getIdFromBlock(block)
                    + " key="
                    + block.getTranslationKey()
                    + " tab="
                    + tab(tab)
                    + " item="
                    + Item.getItemFromBlock(block).getRegistryName()
                    + " flammability="
                    + block.getFlammability(world, BlockPos.ORIGIN, EnumFacing.UP)
                    + " encouragement="
                    + block.getFireSpreadSpeed(world, BlockPos.ORIGIN, EnumFacing.UP)
                    + " randomTicks="
                    + block.getTickRandomly()
                    + " resistance="
                    + block.getExplosionResistance(world, BlockPos.ORIGIN, null, null)
            );

            for (IBlockState state : block.getBlockState().getValidStates()) {
                lines.add("  " + state + " " + guard(() -> state(block, state, world)));
            }
        }
    }

    private static String state(Block block, IBlockState state, World world) {
        Material material = state.getMaterial();
        SoundType sound = block.getSoundType(state, world, ORIGIN, null);
        Item dropped = block.getItemDropped(state, new Random(0), 0);

        return "meta="
            + block.getMetaFromState(state)
            + " hardness="
            + state.getBlockHardness(world, ORIGIN)
            + " light="
            + state.getLightValue(world, ORIGIN)
            + " opacity="
            + state.getLightOpacity(world, ORIGIN)
            + " full="
            + state.isFullCube()
            + " opaque="
            + state.isOpaqueCube()
            + " normal="
            + state.isNormalCube()
            + " render="
            + state.getRenderType()
            + " power="
            + state.canProvidePower()
            + " neighborBrightness="
            + state.useNeighborBrightness()
            + " box="
            + state.getBoundingBox(world, ORIGIN)
            + " slipperiness="
            + block.getSlipperiness(state, world, ORIGIN, null)
            + " tool="
            + block.getHarvestTool(state)
            + " level="
            + block.getHarvestLevel(state)
            + " material="
            + material.getMaterialMapColor().colorIndex
            + "/"
            + material.isLiquid()
            + "/"
            + material.isSolid()
            + "/"
            + material.blocksMovement()
            + "/"
            + material.getCanBurn()
            + "/"
            + material.isReplaceable()
            + "/"
            + material.isToolNotRequired()
            + "/"
            + material.getPushReaction()
            + " sound="
            + sound.getVolume()
            + "/"
            + sound.getPitch()
            + "/"
            + sound.getBreakSound().getRegistryName()
            + "/"
            + sound.getStepSound().getRegistryName()
            + "/"
            + sound.getPlaceSound().getRegistryName()
            + "/"
            + sound.getHitSound().getRegistryName()
            + "/"
            + sound.getFallSound().getRegistryName()
            + " drops="
            + (dropped == null ? "-" : dropped.getRegistryName())
            + "x"
            + block.quantityDropped(state, 0, new Random(0))
            + " damageDropped="
            + block.damageDropped(state);
    }

    private static void items(List<String> lines, Predicate<ResourceLocation> ours) {
        lines.add("# items");

        for (Item item : Item.REGISTRY) {
            if (!ours.test(item.getRegistryName())) {
                continue;
            }

            CreativeTabs tab = item.getCreativeTab();
            lines.add(
                item.getRegistryName()
                    + " id="
                    + Item.getIdFromItem(item)
                    + " key="
                    + item.getTranslationKey()
                    + " tab="
                    + tab(tab)
                    + " stack="
                    + item.getItemStackLimit(new ItemStack(item))
                    + " damage="
                    + item.getMaxDamage(new ItemStack(item))
                    + " subtypes="
                    + item.getHasSubtypes()
                    + " block="
                    + (item instanceof ItemBlock itemBlock ? itemBlock.getBlock().getRegistryName() : "-")
            );
        }
    }

    private static void creativeTabs(List<String> lines, Predicate<ResourceLocation> ours) {
        lines.add("# creative tabs");

        for (CreativeTabs tab : CreativeTabs.CREATIVE_TAB_ARRAY) {
            if (tab == null) {
                continue;
            }

            NonNullList<ItemStack> stacks = NonNullList.create();

            for (Item item : Item.REGISTRY) {
                if (ours.test(item.getRegistryName())) {
                    item.getSubItems(tab, stacks);
                }
            }

            if (!stacks.isEmpty()) {
                StringBuilder line = new StringBuilder(tab(tab)).append(':');
                stacks.forEach(stack -> line.append(' ').append(stack(stack)));
                lines.add(line.toString());
            }
        }
    }

    private static void oreDictionary(List<String> lines, Predicate<ResourceLocation> ours) {
        lines.add("# ore dictionary");

        for (String name : OreDictionary.getOreNames()) {
            for (ItemStack stack : OreDictionary.getOres(name)) {
                if (ours.test(stack.getItem().getRegistryName())) {
                    lines.add(name + " " + stack(stack));
                }
            }
        }
    }

    private static void recipes(List<String> lines, Predicate<ResourceLocation> ours) {
        lines.add("# recipes");

        for (IRecipe recipe : CraftingManager.REGISTRY) {
            ItemStack output = recipe.getRecipeOutput();

            if (!ours.test(recipe.getRegistryName()) && !ours.test(output.getItem().getRegistryName())) {
                continue;
            }

            StringBuilder line = new StringBuilder(String.valueOf(recipe.getRegistryName())).append(" -> ")
                .append(stack(output));

            for (Ingredient ingredient : recipe.getIngredients()) {
                line.append(" [");

                for (ItemStack stack : ingredient.getMatchingStacks()) {
                    line.append(stack(stack)).append(' ');
                }

                line.append(']');
            }

            lines.add(line.toString());
        }
    }

    private static void smelting(List<String> lines, Predicate<ResourceLocation> ours) {
        lines.add("# smelting");
        FurnaceRecipes furnace = FurnaceRecipes.instance();
        List<String> recipes = new ArrayList<>();

        for (Map.Entry<ItemStack, ItemStack> entry : furnace.getSmeltingList().entrySet()) {
            if (ours.test(entry.getKey().getItem().getRegistryName())
                || ours.test(entry.getValue().getItem().getRegistryName())) {
                recipes.add(
                    stack(entry.getKey())
                        + " -> "
                        + stack(entry.getValue())
                        + " xp="
                        + furnace.getSmeltingExperience(entry.getValue())
                );
            }
        }

        // The furnace keeps its recipes in a hash map of item stacks, whose order changes from run to run.
        recipes.sort(null);
        lines.addAll(recipes);
    }

    private static void sounds(List<String> lines, Predicate<ResourceLocation> ours) {
        lines.add("# sound events");
        List<String> names = new ArrayList<>();

        for (SoundEvent sound : SoundEvent.REGISTRY) {
            if (ours.test(sound.getRegistryName())) {
                names.add(String.valueOf(sound.getRegistryName()));
            }
        }

        // By name only: sound events are synced to clients by name and never saved, so their ids are not content.
        names.sort(null);
        lines.addAll(names);
    }

    private static void biomes(List<String> lines, Predicate<ResourceLocation> ours) {
        lines.add("# biomes");

        for (Biome biome : Biome.REGISTRY) {
            if (!ours.test(biome.getRegistryName())) {
                continue;
            }

            StringBuilder line = new StringBuilder(String.valueOf(biome.getRegistryName())).append(" id=")
                .append(Biome.getIdForBiome(biome))
                .append(" temperature=")
                .append(biome.getDefaultTemperature())
                .append(" rainfall=")
                .append(biome.getRainfall())
                .append(" height=")
                .append(biome.getBaseHeight())
                .append('/')
                .append(biome.getHeightVariation())
                .append(" types=")
                .append(BiomeDictionary.getTypes(biome).stream().map(BiomeDictionary.Type::getName).sorted().toList());

            for (EnumCreatureType type : EnumCreatureType.values()) {
                line.append(' ')
                    .append(type)
                    .append('=')
                    .append(
                        biome.getSpawnableList(type)
                            .stream()
                            .map(
                                entry -> entry.entityClass.getName()
                                    + "*"
                                    + entry.itemWeight
                                    + "("
                                    + entry.minGroupCount
                                    + "-"
                                    + entry.maxGroupCount
                                    + ")"
                            )
                            .toList()
                    );
            }

            lines.add(line.toString());
        }
    }

    /**
     * Every registration with Caves &amp; Cliffs API, one section per kind: its id, what else it says, its owner and,
     * last as it has spaces, where it applies.
     */
    private static void ccapi(List<String> lines, Predicate<ResourceLocation> ours) {
        List<Registrations.Registration> registrations = Registrations.all();

        for (Registrations.Kind kind : Registrations.Kind.values()) {
            lines.add("# " + kind.plural());
            registrations.stream()
                .filter(registration -> registration.kind() == kind && ours.test(registration.id()))
                .forEach(
                    registration -> lines.add(
                        registration.id()
                            + (registration.details().isEmpty() ? "" : " " + registration.details())
                            + " owner="
                            + registration.owner()
                            + " scope="
                            + registration.scope()
                    )
                );
        }

        lines.add("# cave biomes");

        for (int dimension : DimensionManager.getStaticDimensionIDs()) {
            for (Climate.Entry<Biome> entry : CaveBiomes.registered(dimension)) {
                if (ours.test(entry.value().getRegistryName())) {
                    lines.add(dimension + " " + entry.value().getRegistryName() + " " + entry.parameters());
                }
            }
        }
    }

    /** A tab by its index, since its label is only readable on the client. */
    private static String tab(@Nullable CreativeTabs tab) {
        for (int i = 0; i < CreativeTabs.CREATIVE_TAB_ARRAY.length; i++) {
            if (CreativeTabs.CREATIVE_TAB_ARRAY[i] == tab && tab != null) {
                return "#" + i;
            }
        }

        return "-";
    }

    private static String stack(ItemStack stack) {
        return stack.getItem().getRegistryName() + ":" + stack.getMetadata() + "x" + stack.getCount();
    }

    /** A property some block refuses outside a real world reads as the error instead of failing the dump. */
    private static String guard(Supplier<String> value) {
        try {
            return value.get();
        } catch (RuntimeException e) {
            return "error=" + e;
        }
    }
}
