package me.darkz70.vdsloader.client;

import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Client-only entry point for VDSLoader.
 *
 * <p>This module contains presentation code and assets only: models, textures,
 * sounds, particles and GUI screens. It must not contain gameplay mechanics;
 * those are implemented by the separate server-only mod.
 */
public final class VDSLoaderClientMod implements ClientModInitializer {

    public static final String MOD_ID = "vdsloader";

    public static final Logger LOGGER = LogManager.getLogger("VDSLoader Client");

    @Override
    public void onInitializeClient() {
        LOGGER.info("VDSLoader Client initialized; presentation assets and GUI only.");
    }
}
