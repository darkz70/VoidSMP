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
	void managementIsGivenOnlyToDarkz42iAndVerteVakalaByDefault() {
		LoaderConfig config = LoaderConfig.defaults();

		assertEquals(java.util.List.of("darkz42i", "verte_vakala"), config.getAdminUsernames());
		assertTrue(config.isAdminUsername("darkz42i"));
		assertTrue(config.isAdminUsername("verte_vakala"));
		// Сравнение ника без учёта регистра.
		assertTrue(config.isAdminUsername("DARKZ42I"));
		assertTrue(config.isAdminUsername("Verte_Vakala"));
		// Все остальные ники управлением не получают.
		assertFalse(config.isAdminUsername("some_player"));
		assertFalse(config.isAdminUsername("darkz42"));
		assertFalse(config.isAdminUsername(""));
		assertFalse(config.isAdminUsername(null));
	}

	@Test
	void adminUsernamesRoundTripAndMissingKeyUsesDefaultList() throws Exception {
		Path file = tempDir.resolve("vdsloader-server.properties");
		new LoaderConfig("code", true, java.util.List.of("alice", "bob")).save(file);
		assertEquals(java.util.List.of("alice", "bob"), LoaderConfig.load(file).getAdminUsernames());

		// Старый конфиг без adminUsernames: список по умолчанию (darkz42i, verte_vakala).
		Files.writeString(file, "activationCode=code\nrequireActivation=true\n");
		LoaderConfig legacy = LoaderConfig.load(file);
		assertTrue(legacy.isAdminUsername("darkz42i"));
		assertTrue(legacy.isAdminUsername("verte_vakala"));
		assertFalse(legacy.isAdminUsername("alice"));
	}

	@Test
	void blankAdminEntriesAreIgnored() {
		LoaderConfig config = new LoaderConfig("code", true, java.util.List.of(" alice ", "", "  ", "bob"));

		assertEquals(java.util.List.of("alice", "bob"), config.getAdminUsernames());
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
