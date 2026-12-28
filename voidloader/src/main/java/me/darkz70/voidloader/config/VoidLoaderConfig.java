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

/** Settings stored in .minecraft/config/voidloader.json. */
public final class VoidLoaderConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile VoidLoaderConfig instance = new VoidLoaderConfig();

    public boolean enabled = true;

    /** Empty by default: content is not loaded on any server. */
    public List<String> allowedServers = new ArrayList<>();

    public String manifestUrl = "";
    public boolean verbose = true;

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
                VoidLoaderMod.LOGGER.warn("Could not read {}; using defaults", file, e);
            }
        }
        if (loaded == null) {
            loaded = new VoidLoaderConfig();
        }
        if (loaded.allowedServers == null) {
            loaded.allowedServers = new ArrayList<>();
        }
        if (loaded.manifestUrl == null) {
            loaded.manifestUrl = "";
        }
        instance = loaded;
        save();
        VoidLoaderMod.LOGGER.info("VoidLoader: config {}; allowed servers: {}",
                file, loaded.allowedServers.isEmpty() ? "<none>" : loaded.allowedServers);
    }

    public static void save() {
        Path file = configFile();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (IOException e) {
            VoidLoaderMod.LOGGER.warn("Could not save {}", file, e);
        }
    }

    /** Compares hosts without ports, case, brackets, or a trailing dot. */
    public boolean isAllowed(String host) {
        if (allowedServers == null || allowedServers.isEmpty() || host == null || host.isBlank()) {
            return false;
        }
        String normalized = normalize(host);
        if (normalized.isEmpty()) {
            return false;
        }
        for (String allowed : allowedServers) {
            if (allowed == null) {
                continue;
            }
            String normalizedAllowed = normalize(allowed);
            if (!normalizedAllowed.isEmpty() && normalized.equals(normalizedAllowed)) {
                return true;
            }
        }
        return false;
    }

    public static String normalize(String host) {
        String value = host.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("[")) {
            int closingBracket = value.indexOf(']');
            if (closingBracket > 0) {
                value = value.substring(1, closingBracket);
            }
        } else {
            int firstColon = value.indexOf(':');
            int lastColon = value.lastIndexOf(':');
            if (firstColon >= 0 && firstColon == lastColon
                    && value.substring(firstColon + 1).chars().allMatch(Character::isDigit)) {
                value = value.substring(0, firstColon);
            }
        }
        while (value.endsWith(".")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }
}
