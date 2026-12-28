package me.darkz70.voidloader.content;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import me.darkz70.voidloader.VoidLoaderMod;
import me.darkz70.voidloader.config.VoidLoaderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Следит за подключением к серверам: решает, надо ли грузи�ить контент, и
 * запускает фоновую загрузку. Ключевая проверка — адрес сервера по белому
 * списку: на всех остальных серверах (и в одиночной игре) контент не
 * загружается вообще.
 */
 */
public final class SessionManager {

    private static final Logger LOGGER = LogManager.getLogger("VoidLoader");

    /** Счётчик сессий: позволяет отличить новое подключение от старого потока загрузки. */
    private static final AtomicInteger SESSION_IDS = new AtomicInteger();

    private static volatile ContentSession activeSession;

    private SessionManager() {
    }

    /** Вызывается при входе на сервер (PLAY-состояние). */
    public static void onJoin(Minecraft client) {
        VoidLoaderConfig config = VoidLoaderConfig.get();
        if (!config.enabled) {
            log(config, "загрузчик выключен в конфиге — пропускаем");
            return;
        }

        ServerData server = client.getCurrentServer();
        if (server == null) {
            // currentServer == null бывает в одиночной игре/на локальном сервере —
            // там контент не нужен и не загружается.
            log(config, "локальный мир — контент не загружаем");
            return;
        }

        String host = server.ip;
        if (!config.isAllowed(host)) {
            log(config, "сервер \"" + host + "\" не в белом списке — контент не загружаем");
            return;
        }

        // Предыдущая загрузка (если игрок быстро переподключился) больше не актуальна.
        ContentSession previous = activeSession;
        if (previous != null) {
            previous.cancel();
        }

        ContentSession session = new ContentSession(client, host, SESSION_IDS.incrementAndGet());
        activeSession = session;
        log(config, "сервер \"" + host + "\" разрешён — запускаю автодоставку контента");
        session.start();
    }

    /** Вызывается при отключении от сервера (в том числе при выходе в главное меню). */
    public static void onDisconnect(Minecraft client) {
        ContentSession session = activeSession;
        if (session != null) {
            session.cancel();
            activeSession = null;
        }
        // Убираем контент-пак из клиента и перезагружаем ресурсы — в меню/другом
        // мире контента быть не должно.
        ContentPackApplier.clear(client);
    }

    /** Завершение загрузки: применяем контент на клиентском потоке. */
    static void onLoaded(ContentSession session, Path contentRoot) {
        if (session.isCancelled() || session != activeSession) {
            log(VoidLoaderConfig.get(), "сессия уже неактуальна — контент не применяем");
            return;
        }
        VoidLoaderConfig config = VoidLoaderConfig.get();
        clientExecute(session.client, () -> {
            boolean ok = ContentPackApplier.apply(session.client, contentRoot);
            if (ok) {
                log(config, "контент применён для сервера \"" + session.host + "\"");
            } else {
                log(config, "не удалось применить контент (подробности выше)");
            }
        });
    }

    /** Ошибка загрузки контента. */
    static void onFailed(ContentSession session, String message) {
        if (session.isCancelled() || session != activeSession) {
            return;
        }
        LOGGER.warn("VoidLoader: не удалось доставить контент с сервера \"{}\": {}", session.host, message);
    }

    /** Выполнить задачу на клиентском потоке (если клиент ещё жив). */
    static void clientExecute(Minecraft client, Runnable task) {
        try {
            client.execute(task);
        } catch (Exception e) {
            LOGGER.warn("VoidLoader: не удалось выполнить задачу на клиентском потоке", e);
        }
    }

    private static void log(VoidLoaderConfig config, String message) {
        if (config.verbose) {
            LOGGER.info("VoidLoader: {}", message);
        }
    }

    /** Одна сессия автодоставки для одного подключения. */
    static final class ContentSession {
        final Minecraft client;
        final String host;
        final int id;
        volatile boolean cancelled;

        ContentSession(Minecraft client, String host, int id) {
            this.client = client;
            this.host = host;
            this.id = id;
        }

        boolean isCancelled() {
            return cancelled;
        }

        void cancel() {
            cancelled = true;
        }

        void start() {
            Thread thread = new Thread(this::run, "VoidLoader-fetch-" + id);
            thread.setDaemon(true);
            thread.start();
        }

        private void run() {
            try {
                Path contentRoot = new PackDownloader(host).downloadContent();
                onLoaded(this, contentRoot);
            } catch (Exception e) {
                if (!cancelled) {
                    LOGGER.warn("VoidLoader: ошибка загрузки контента", e);
                    onFailed(this, e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        }
    }
}
