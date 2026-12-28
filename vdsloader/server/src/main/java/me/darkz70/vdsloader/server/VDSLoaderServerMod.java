package me.darkz70.vdsloader.server;

import net.fabricmc.api.ModInitializer;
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

    @Override
    public void onInitialize() {
        LOGGER.info("VDSLoader Server initialized; gameplay logic is server-side only.");
    }
}
