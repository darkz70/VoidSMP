package me.darkz70.voidloader.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import me.darkz70.voidloader.VoidLoaderMod;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Настройки VoidLoader — {@code .minecraft/config/voidloader.json}.
 * <p>
 * Главное поле — {@link #allowedServers}: белый список адресов серверов, на
 * которых контент вообще загружается. Список пуст = контент не загружается
 * нигде (безопасный вариант по умолчанию).
 */
public final class VoidLoaderConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static volatile VoidLoaderConfig instance = new VoidLoaderConfig();

    /** Включён ли загрузчик вообще. */
    public boolean enabled = true;

    /** Белый список адресов серверов (хост, без порта). Пустой = никуда не загружаем. */
    public List<String> allowedServers = new ArrayList<>();

    /** URL JSON-манифеста контент-пака (версия + ссылка на zip + sha1). */
    public String manifestUrl = "";

    /** Подробный лог в консоль. */
    public boolean verbose = true;

    /** Удалять распакованный контент при выходе с сервера (zip-кэш остаётся). */
    public boolean clearContentOnExit = false;

    public static VoidLoaderConfig get() {
        return instance;
    }

    public static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("voidloader.json");
    }

    public static void load() {
        Path file = configFile();
        VoidLoaderConfig loaded = null;
        if (Files.isRegularFile(file)) {
            try {
                loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), VoidLoaderConfig.class);
            } catch (Exception e) {
                VoidLoaderMod.LOGGER.warn("Не удалось прочитать {}, используются значения по умолчанию", file, e);
            }
        }
        if (loaded == null) {
            loaded = new VoidLoaderConfig();
        }
        instance = loaded;
        // Первый запуск (или битый файл) — сохраняем аккуратно распарсенный конфиг.
        save();
        VoidLoaderMod.LOGGER.info("VoidLoader: конфиг {}. Разрешённые серверы: {}",
                file, loaded.allowedServers.isEmpty() ? "<ни один>" : loaded.allowedServers);
    }

    public static void save() {
        Path file = configFile();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (IOException e) {
            VoidLoaderMod.LOGGER.warn("Не удалось сохранить {}", file, e);
        }
    }

    /**
     * Разрешён ли этот адрес сервера. Сравнивается хост без порта, регистр и
     * завершающие точки игнорируются, чтобы {@code MC.Example.NET:} и
     * {@code mc.example.net} считались одним и тем же адресом.
     */
    public boolean isAllowed(String host) {
        if (allowedServers == null || allowedServers.isEmpty() || host == null || host.isBlank()) {
            return false;
        }
        String normalized = normalize(host);
        for (String allowed : allowedServers) {
            if (normalized.equals(normalize(allowed))) {
                return true;
            }
        }
        return false;
    }

    /** Базовая нормализация адреса: низкий регистр, без порта и завершающей точки. */
    public static String normalize(String host) {
        String h = host.trim().toLowerCase(Locale.ROOT);
        int colon = h.indexOf(':');
        if (colon >= 0) {
            h = h.substring(0, colon);
        }
        if (h.endsWith(".")) {
            h = h.substring(0, h.length() - 1);
        }
        return h;
    }
}
