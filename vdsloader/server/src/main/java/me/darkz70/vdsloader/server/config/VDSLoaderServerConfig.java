package me.darkz70.vdsloader.server.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Server-only settings stored in config/vdsloader-server.json. */
public final class VDSLoaderServerConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Controls VDSLoader server gameplay logic after Fabric initialization.
     * It does not control which JARs Fabric Loader loads.
     */
    public boolean loadMods = true;

    public boolean verbose = true;

    public VDSLoaderServerConfig() {
    }

    /** Reads a config file, returning defaults when the file does not exist. */
    public static VDSLoaderServerConfig read(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return new VDSLoaderServerConfig();
        }
        try {
            VDSLoaderServerConfig config = GSON.fromJson(
                    Files.readString(file, StandardCharsets.UTF_8),
                    VDSLoaderServerConfig.class);
            if (config == null) {
                throw new IOException("Server config is empty: " + file);
            }
            return config;
        } catch (JsonParseException e) {
            throw new IOException("Cannot parse server config: " + file, e);
        }
    }

    /** Writes the config, creating its parent directory when necessary. */
    public void write(Path file) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, GSON.toJson(this) + "\n", StandardCharsets.UTF_8);
    }

    public boolean isLoadModsEnabled() {
        return loadMods;
    }
}
