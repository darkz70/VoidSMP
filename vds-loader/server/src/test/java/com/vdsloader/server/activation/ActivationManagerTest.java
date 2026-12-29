package com.vdsloader.server.activation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Тесты серверной активации лоадера: код, блокировка попыток, отключение, персистентность. */
class ActivationManagerTest {
	private static final long FIXED_TIME = 1_700_000_000_000L;

	@TempDir
	Path tempDir;

	private ActivationManager manager;

	@BeforeEach
	void setUp() {
		manager = new ActivationManager(new LoaderConfig("894212042", true), () -> FIXED_TIME);
	}

	@Test
	void correctCodeActivates() {
		ActivationResult result = manager.tryActivate("894212042", "ServerOwner");

		assertEquals(ActivationResult.ACTIVATED, result);
		assertTrue(manager.isActivated());
		assertTrue(manager.isEffectivelyActivated());
		assertEquals("ServerOwner", manager.getActivatedBy());
		assertEquals(FIXED_TIME, manager.getActivatedAtMillis());
		assertEquals(0, manager.getFailedAttempts());
	}

	@Test
	void wrongCodeDoesNotActivateAndCountsAttempt() {
		ActivationResult result = manager.tryActivate("000000000", "Player");

		assertEquals(ActivationResult.WRONG_CODE, result);
		assertFalse(manager.isActivated());
		assertFalse(manager.isEffectivelyActivated());
		assertEquals(1, manager.getFailedAttempts());
	}

	@Test
	void nullAndBlankCodesAreRejectedWithoutCrashing() {
		assertEquals(ActivationResult.WRONG_CODE, manager.tryActivate(null, "Player"));
		assertEquals(ActivationResult.WRONG_CODE, manager.tryActivate("   ", "Player"));
		assertFalse(manager.isActivated());
	}

	@Test
	void repeatedWrongCodesLockUntilReload() {
		for (int i = 1; i < ActivationManager.MAX_FAILED_ATTEMPTS; i++) {
			assertEquals(ActivationResult.WRONG_CODE, manager.tryActivate("wrong", "Player"));
		}
		// Последняя попытка исчерпывает лимит и блокирует менеджер.
		assertEquals(ActivationResult.LOCKED, manager.tryActivate("wrong", "Player"));
		assertTrue(manager.isLocked());
		// Даже правильный код теперь не работает до reload.
		assertEquals(ActivationResult.LOCKED, manager.tryActivate("894212042", "Player"));
		assertFalse(manager.isActivated());

		manager.resetAttempts();
		assertFalse(manager.isLocked());
		assertEquals(ActivationResult.ACTIVATED, manager.tryActivate("894212042", "ServerOwner"));
	}

	@Test
	void secondActivationIsIdempotentAndKeepsFirstActor() {
		assertEquals(ActivationResult.ACTIVATED, manager.tryActivate("894212042", "ServerOwner"));

		assertEquals(ActivationResult.ALREADY_ACTIVATED, manager.tryActivate("894212042", "Other"));
		assertEquals("ServerOwner", manager.getActivatedBy());
		assertEquals(0, manager.getFailedAttempts());
	}

	@Test
	void deactivateRequiresCorrectCode() {
		assertEquals(ActivationResult.NOT_ACTIVATED, manager.tryDeactivate("894212042"));

		manager.tryActivate("894212042", "ServerOwner");
		assertEquals(ActivationResult.WRONG_CODE, manager.tryDeactivate("000000000"));
		assertTrue(manager.isActivated());

		assertEquals(ActivationResult.DEACTIVATED, manager.tryDeactivate("894212042"));
		assertFalse(manager.isActivated());
		assertFalse(manager.isEffectivelyActivated());
	}

	@Test
	void activationNotRequiredMeansEffectivelyActive() {
		ActivationManager open = new ActivationManager(new LoaderConfig("whatever", false), () -> FIXED_TIME);

		assertFalse(open.isActivated());
		assertTrue(open.isEffectivelyActivated());
	}

	@Test
	void activationSurvivesSaveAndLoad() throws Exception {
		manager.tryActivate("894212042", "ServerOwner");
		Path state = tempDir.resolve("vdsloader-state.properties");
		manager.saveState(state);

		ActivationManager restored = new ActivationManager(new LoaderConfig("894212042", true));
		restored.loadState(state);

		assertTrue(restored.isActivated());
		assertEquals("ServerOwner", restored.getActivatedBy());
		assertEquals(FIXED_TIME, restored.getActivatedAtMillis());
	}

	@Test
	void failedAttemptsSurviveSaveAndLoadLocksManager() throws Exception {
		manager.tryActivate("wrong", "Player");
		manager.tryActivate("wrong", "Player");
		Path state = tempDir.resolve("vdsloader-state.properties");
		manager.saveState(state);

		ActivationManager restored = new ActivationManager(new LoaderConfig("894212042", true));
		restored.loadState(state);

		assertEquals(2, restored.getFailedAttempts());
		assertFalse(restored.isActivated());
	}

	@Test
	void reloadConfigReplacesCodeAndResetsAttempts() {
		manager.tryActivate("wrong", "Player");
		manager.tryActivate("wrong", "Player");

		manager.reloadConfig(new LoaderConfig("my-new-code", true));

		assertEquals(0, manager.getFailedAttempts());
		assertEquals(ActivationResult.WRONG_CODE, manager.tryActivate("894212042", "Player"));
		assertEquals(ActivationResult.ACTIVATED, manager.tryActivate("my-new-code", "ServerOwner"));
	}
}
