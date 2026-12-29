package me.darkz70.vdsloader.server.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VDSLoaderServerConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void createsDefaultsWhenFileIsMissing() throws IOException {
        Path file = tempDir.resolve("config/vdsloader-server.json");
        VDSLoaderServerConfig config = VDSLoaderServerConfig.read(file);

        assertTrue(config.isLoadModsEnabled());
        assertTrue(config.verbose);

        config.write(file);
        assertTrue(Files.isRegularFile(file));
        assertTrue(VDSLoaderServerConfig.read(file).isLoadModsEnabled());
    }

    @Test
    void readsDisabledLoadModsAndKeepsOtherDefaults() throws IOException {
        Path file = tempDir.resolve("vdsloader-server.json");
        Files.writeString(file, "{\"loadMods\":false}", StandardCharsets.UTF_8);

        VDSLoaderServerConfig config = VDSLoaderServerConfig.read(file);

        assertFalse(config.isLoadModsEnabled());
        assertTrue(config.verbose);
    }

    @Test
    void rejectsMalformedJson() throws IOException {
        Path file = tempDir.resolve("vdsloader-server.json");
        Files.writeString(file, "{not-json", StandardCharsets.UTF_8);

        assertThrows(IOException.class, () -> VDSLoaderServerConfig.read(file));
    }
}
