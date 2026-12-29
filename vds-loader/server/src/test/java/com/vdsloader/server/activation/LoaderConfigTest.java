package com.vdsloader.server.activation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Тесты серверного конфига VDSLoader: значения по умолчанию, создание и чтение файла. */
class LoaderConfigTest {
	@TempDir
	Path tempDir;

	@Test
	void defaultsUseRequestedActivationCodeAndRequireActivation() {
		LoaderConfig config = LoaderConfig.defaults();

		assertEquals("894212042", config.getActivationCode());
		assertTrue(config.isRequireActivation());
	}

	@Test
	void blankCodeFallsBackToDefault() {
		assertEquals("894212042", new LoaderConfig(null, true).getActivationCode());
		assertEquals("894212042", new LoaderConfig("  ", true).getActivationCode());
		assertEquals("my-code", new LoaderConfig("  my-code  ", true).getActivationCode());
	}

	@Test
	void loadCreatesFileWithDefaultsAndWarningWhenMissing() throws Exception {
		Path file = tempDir.resolve("config/vdsloader-server.properties");

		LoaderConfig config = LoaderConfig.load(file);

		assertEquals("894212042", config.getActivationCode());
		assertTrue(config.isRequireActivation());
		assertTrue(Files.exists(file));
		assertTrue(Files.readString(file).contains("НЕ публикуйте"));
	}

	@Test
	void savedConfigRoundTrips() throws Exception {
		Path file = tempDir.resolve("vdsloader-server.properties");
		new LoaderConfig("custom-code-1", false).save(file);

		LoaderConfig loaded = LoaderConfig.load(file);

		assertEquals("custom-code-1", loaded.getActivationCode());
		assertFalse(loaded.isRequireActivation());
	}

	@Test
	void missingKeysFallBackToDefaults() throws Exception {
		Path file = tempDir.resolve("vdsloader-server.properties");
		Files.writeString(file, "unrelatedKey=42\n");

		LoaderConfig loaded = LoaderConfig.load(file);

		assertEquals("894212042", loaded.getActivationCode());
		assertTrue(loaded.isRequireActivation());
	}
}
