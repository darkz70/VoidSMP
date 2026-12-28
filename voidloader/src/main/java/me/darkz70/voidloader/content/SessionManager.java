package me.darkz70.voidloader.content;

import java.util.concurrent.atomic.AtomicInteger;
import me.darkz70.voidloader.config.VoidLoaderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Starts content delivery only for an allowed multiplayer server session. */
public final class SessionManager {

    private static final Logger LOGGER = LogManager.getLogger("VoidLoader");
    private static final AtomicInteger SESSION_IDS = new AtomicInteger();

    private static volatile ContentSession activeSession;

    private SessionManager() {
    }

    /** Called from ClientPlayConnectionEvents.JOIN. */
    public static void onJoin(Minecraft client) {
        // A new connection must never inherit the previous server's content.
        ContentPackApplier.clear(client);
        ContentSession previous = activeSession;
        if (previous != null) {
            previous.cancel();
            activeSession = null;
        }

        VoidLoaderConfig config = VoidLoaderConfig.get();
        if (!config.enabled) {
            log(config, "loader is disabled");
            return;
        }
        if (client.isLocalServer()) {
            log(config, "local world: content is not loaded");
            return;
        }

        ServerData server = client.getCurrentServer();
        if (server == null) {
            log(config, "no multiplayer server: content is not loaded");
            return;
        }
        if (!config.isAllowed(server.ip)) {
            log(config, "server \"" + server.ip + "\" is not allowed");
            return;
        }

        ContentSession session = new ContentSession(client, server.ip, SESSION_IDS.incrementAndGet());
        activeSession = session;
        log(config, "server \"" + server.ip + "\" is allowed; starting content delivery");
        session.start();
    }

    /** Called from ClientPlayConnectionEvents.DISCONNECT. */
    public static void onDisconnect(Minecraft client) {
        ContentSession session = activeSession;
        if (session != null) {
            session.cancel();
            activeSession = null;
        }
        ContentPackApplier.clear(client);
    }

    /** Applies a downloaded pack on the client thread, rechecking the session. */
    static void onLoaded(ContentSession session, ContentPackData content) {
        if (!isActive(session)) {
            return;
        }
        clientExecute(session.client, () -> {
            if (!isActive(session)) {
                return;
            }
            if (!isCurrentServerAllowed(session)) {
                ContentPackApplier.clear(session.client);
                return;
            }
            boolean applied = ContentPackApplier.apply(session.client, content);
            if (applied) {
                log(VoidLoaderConfig.get(), "content applied for \"" + session.host + "\"");
            } else {
                log(VoidLoaderConfig.get(), "content could not be applied");
            }
        });
    }

    static void onFailed(ContentSession session, String message) {
        if (isActive(session)) {
            LOGGER.warn("VoidLoader: content delivery failed for \"{}\": {}", session.host, message);
        }
    }

    private static boolean isActive(ContentSession session) {
        return !session.cancelled && activeSession == session;
    }

    private static boolean isCurrentServerAllowed(ContentSession session) {
        Minecraft client = session.client;
        if (client.isLocalServer()) {
            return false;
        }
        ServerData server = client.getCurrentServer();
        if (server == null || !VoidLoaderConfig.get().isAllowed(server.ip)) {
            return false;
        }
        return VoidLoaderConfig.normalize(server.ip).equals(VoidLoaderConfig.normalize(session.host));
    }

    static void clientExecute(Minecraft client, Runnable task) {
        try {
            client.execute(task);
        } catch (Exception e) {
            LOGGER.warn("VoidLoader: could not schedule a client task", e);
        }
    }

    private static void log(VoidLoaderConfig config, String message) {
        if (config.verbose) {
            LOGGER.info("VoidLoader: {}", message);
        }
    }

    private static final class ContentSession {
        private final Minecraft client;
        private final String host;
        private final int id;
        private volatile boolean cancelled;
        private volatile Thread thread;

        private ContentSession(Minecraft client, String host, int id) {
            this.client = client;
            this.host = host;
            this.id = id;
        }

        private void cancel() {
            cancelled = true;
            Thread currentThread = thread;
            if (currentThread != null) {
                currentThread.interrupt();
            }
        }

        private void start() {
            if (cancelled) {
                return;
            }
            Thread newThread = new Thread(this::run, "VoidLoader-fetch-" + id);
            newThread.setDaemon(true);
            thread = newThread;
            newThread.start();
            if (cancelled) {
                newThread.interrupt();
            }
        }

        private void run() {
            if (cancelled) {
                return;
            }
            try {
                ContentPackData content = new PackDownloader(host).downloadContent();
                onLoaded(this, content);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                if (!cancelled) {
                    onFailed(this, e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        }
    }
}
