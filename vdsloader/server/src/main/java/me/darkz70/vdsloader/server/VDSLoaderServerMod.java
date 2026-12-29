package me.darkz70.vdsloader.server;

import java.io.IOException;
import java.nio.file.Path;
import me.darkz70.vdsloader.server.config.VDSLoaderServerConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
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
        Path file = FabricLoader.getInstance().getConfigDir().resolve("vdsloader-server.json");
        try {
            config = VDSLoaderServerConfig.read(file);
            config.write(file);
        } catch (IOException | RuntimeException e) {
            // Fail closed if the operator's configuration cannot be read.
            config = new VDSLoaderServerConfig();
            config.loadMods = false;
            LOGGER.warn("Could not load {}; VDSLoader server logic is disabled", file, e);
        }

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
}
