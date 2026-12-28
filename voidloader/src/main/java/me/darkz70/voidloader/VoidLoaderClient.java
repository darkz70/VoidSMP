package me.darkz70.voidloader;

import me.darkz70.voidloader.content.SessionManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * Клиентская часть VoidLoader: следит за входом/выходом с сервера и запускает
 * автодоставку контента только на разрешённых серверах.
 */
public final class VoidLoaderClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> SessionManager.onJoin(client));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> SessionManager.onDisconnect(client));
    }
}
