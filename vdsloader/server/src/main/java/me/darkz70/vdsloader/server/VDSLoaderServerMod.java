package me.darkz70.vdsloader.server;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.file.Path;
import me.darkz70.vdsloader.server.config.VDSLoaderServerConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Server-only entry point for VDSLoader.
 *
 * <p>Gameplay mechanics belong in this module: abilities, bosses, recipes,
 * item grants, world generation and event triggers. This JAR is installed only
 * on the server and is not sent to players by this project.
 */
public final class VDSLoaderServerMod implements ModInitializer {

    public static final String MOD_ID = "vdsloader_server";

    public static final Logger LOGGER = LogManager.getLogger("VDSLoader Server");

    private static VDSLoaderServerConfig config = new VDSLoaderServerConfig();

    /** Returns whether VDSLoader server gameplay logic is enabled. */
    public static boolean isLoadModsEnabled() {
        return config.loadMods;
    }

    @Override
    public void onInitialize() {
        loadConfig();
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                dispatcher.register(Commands.literal("vdsloader")
                        .requires(VDSLoaderServerMod::canManage)
                        .then(Commands.literal("reload").executes(VDSLoaderServerMod::reloadConfig))
                        .then(Commands.literal("setLoadMods")
                                .then(Commands.argument("value", BoolArgumentType.bool())
                                        .executes(VDSLoaderServerMod::setLoadMods)))));

        if (!config.loadMods) {
            if (config.verbose) {
                LOGGER.info("VDSLoader Server loadMods=false; gameplay logic is disabled.");
            }
            return;
        }
        if (config.verbose) {
            LOGGER.info("VDSLoader Server initialized; loadMods=true; gameplay logic is server-side only.");
        }
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("vdsloader-server.json");
    }

    private static void loadConfig() {
        Path file = configFile();
        try {
            config = VDSLoaderServerConfig.read(file);
            config.write(file);
        } catch (IOException | RuntimeException e) {
            // Fail closed if the operator's configuration cannot be read.
            config = new VDSLoaderServerConfig();
            config.loadMods = false;
            LOGGER.warn("Could not load {}; VDSLoader server logic is disabled", file, e);
        }
    }

    private static boolean canManage(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        // Use the immutable game-profile name, not a mutable display name.
        return config.canManage(player.getGameProfile().getName());
    }

    private static int reloadConfig(CommandContext<CommandSourceStack> context) {
        if (!canManage(context.getSource())) {
            return 0;
        }
        loadConfig();
        context.getSource().sendSuccess(
                () -> Component.literal("VDSLoader config reloaded; loadMods=" + config.loadMods),
                false);
        return 1;
    }

    private static int setLoadMods(CommandContext<CommandSourceStack> context) {
        if (!canManage(context.getSource())) {
            return 0;
        }
        boolean previous = config.loadMods;
        config.loadMods = BoolArgumentType.getBool(context, "value");
        try {
            config.write(configFile());
        } catch (IOException e) {
            config.loadMods = previous;
            context.getSource().sendFailure(Component.literal("Could not save VDSLoader config"));
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("VDSLoader loadMods=" + config.loadMods),
                false);
        return 1;
    }
}
