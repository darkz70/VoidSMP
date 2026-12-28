package me.darkz70.vdsloader.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import me.darkz70.vdsloader.VDSLoaderMod;
import net.fabricmc.loader.api.FabricLoader;

/** Settings stored in .minecraft/config/vdsloader.json. */
public final class VDSLoaderConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile VDSLoaderConfig instance = new VDSLoaderConfig();

    public boolean enabled = true;

    /** Empty by default: content is not loaded on any server. */
    public List<String> allowedServers = new ArrayList<>();

    public String manifestUrl = "";
    public boolean verbose = true;

    public static VDSLoaderConfig get() {
        return instance;
    }

    public static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("vdsloader.json");
    }

    public static void load() {
        Path file = configFile();
        VDSLoaderConfig loaded = null;
        if (Files.isRegularFile(file)) {
            try {
                loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), VDSLoaderConfig.class);
            } catch (Exception e) {
                VDSLoaderMod.LOGGER.warn("Could not read {}; using defaults", file, e);
            }
        }
        if (loaded == null) {
            loaded = new VDSLoaderConfig();
        }
        if (loaded.allowedServers == null) {
            loaded.allowedServers = new ArrayList<>();
        }
        if (loaded.manifestUrl == null) {
            loaded.manifestUrl = "";
        }
        instance = loaded;
        save();
        VDSLoaderMod.LOGGER.info("VDSLoader: config {}; allowed servers: {}",
                file, loaded.allowedServers.isEmpty() ? "<none>" : loaded.allowedServers);
    }

    public static void save() {
        Path file = configFile();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (IOException e) {
            VDSLoaderMod.LOGGER.warn("Could not save {}", file, e);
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
