package sayys.ccapi.platform.devtools;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.DimensionManager;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.util.BlockSet;
import sayys.ccapi.api.util.BlockStates;

/**
 * {@code /ccapi_dev}: the checks for developing Caves &amp; Cliffs API and the mods built on it, registered only when
 * the system property {@code ccapi.devtools} is {@code true}, as in the dev runs and the production check.
 */
public final class DevCommand extends CommandBase {
    private static final int SERVER_OWNER_PERMISSION_LEVEL = 4;

    @Override
    public String getName() {
        return "ccapi_dev";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/ccapi_dev census <label> [<chunk x> <chunk z> <radius> [<dimension>]] | registry <label> [<mod id>]"
            + " | blockset <block> <name or #ore name>...";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return SERVER_OWNER_PERMISSION_LEVEL;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) {
            throw new WrongUsageException(this.getUsage(sender));
        }

        switch (args[0]) {
            case "census" -> this.census(server, sender, args);
            case "registry" -> this.registry(server, sender, args);
            case "blockset" -> this.blockSet(sender, args);
            default -> throw new WrongUsageException(this.getUsage(sender));
        }
    }

    private static String label(String label) throws CommandException {
        if (!label.matches("[A-Za-z0-9._-]+")) {
            throw new CommandException("A label holds letters, digits, '.', '_' and '-' only");
        }

        return label;
    }

    private void registry(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 2 && args.length != 3) {
            throw new WrongUsageException(this.getUsage(sender));
        }

        String label = label(args[1]);
        @Nullable
        String modId = args.length == 3 ? args[2] : null;

        try {
            // Some blocks read the world for their properties; that belongs on the server thread.
            int lines = server.callFromMainThread(() -> RegistryDump.write(server, label, modId)).get();
            sender.sendMessage(new TextComponentString("Registry " + label + ": " + lines + " lines"));
        } catch (Throwable e) {
            // The production check waits for this reply, so every failure, linkage errors included, must give one.
            throw new CommandException("Registry " + label + " failed: " + e);
        }
    }

    private void census(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 2 && args.length != 5 && args.length != 6) {
            throw new WrongUsageException(this.getUsage(sender));
        }

        String label = label(args[1]);

        int centerX = args.length >= 5 ? parseInt(args[2]) : Census.DEFAULT_CENTER;
        int centerZ = args.length >= 5 ? parseInt(args[3]) : Census.DEFAULT_CENTER;
        int radius = args.length >= 5 ? parseInt(args[4], 0, Census.MAX_RADIUS) : Census.DEFAULT_RADIUS;
        int dimension = args.length == 6 ? parseInt(args[5]) : 0;

        if (!DimensionManager.isDimensionRegistered(dimension)) {
            throw new CommandException("Census " + label + " failed: no dimension " + dimension);
        }

        try {
            // Generation belongs on the server thread; commands from RCON arrive on another one.
            int rows = server.callFromMainThread(() -> Census.write(server, label, dimension, centerX, centerZ, radius))
                .get();
            sender.sendMessage(new TextComponentString("Census " + label + ": " + rows + " rows"));
        } catch (Throwable e) {
            // The production check waits for this reply, so every failure, linkage errors included, must give one.
            throw new CommandException("Census " + label + " failed: " + e);
        }
    }

    /**
     * Tests a block state against a {@link BlockSet} made of the remaining arguments, block names and {@code #} ore
     * dictionary names, so that the set's matching can be seen against the game's own registries and dictionary.
     */
    private void blockSet(ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 3) {
            throw new WrongUsageException(this.getUsage(sender));
        }

        IBlockState state = BlockStates.parse(args[1]);

        if (state == null) {
            throw new CommandException("No block " + args[1]);
        }

        List<String> blocks = new ArrayList<>();
        List<String> oreNames = new ArrayList<>();

        for (int i = 2; i < args.length; i++) {
            if (args[i].startsWith("#")) {
                oreNames.add(args[i].substring(1));
            } else {
                blocks.add(args[i]);
            }
        }

        BlockSet set = blocks.isEmpty()
            ? BlockSet.ofOreNames(oreNames.toArray(String[]::new))
            : BlockSet.of(blocks.toArray(String[]::new)).withOreNames(oreNames.toArray(String[]::new));
        sender.sendMessage(
            new TextComponentString(
                "Block set [" + set + "] " + (set.test(state) ? "matches " : "does not match ") + state
            )
        );
    }

    @Override
    public List<String> getTabCompletions(
        MinecraftServer server,
        ICommandSender sender,
        String[] args,
        @Nullable BlockPos targetPos
    ) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "census", "registry", "blockset") : List.of();
    }
}
