package com.vdsloader.server.activation;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Objects;
import java.util.Properties;
import java.util.function.LongSupplier;

/**
 * Серверная активация VDSLoader.
 *
 * <p>Смысл: серверный мод можно загрузить на сервер только владельцем (JAR лежит в
 * {@code mods/} сервера, игрокам не выдаётся), а игровая механика лоадера дополнительно
 * «заперта», пока владелец не активирует её командой {@code /loader <код>} с максимальным
 * правом OP (уровень 4, см. {@code LoaderCommand}). Украденный и опубликованный где-то ещё
 * клиентский мод без серверного JAR и без кода активации ничего не включает.
 *
 * <p>Состояние (активирован ли, кем и когда, число неверных попыток) хранится отдельно от
 * конфига в {@code config/vdsloader-state.properties} на сервере и не расходится с кодом
 * активации при его смене.
 *
 * <p>Класс намеренно не зависит от Minecraft/Fabric, чтобы его можно было покрыть
 * обычными unit-тестами.
 */
public final class ActivationManager {
	/** Сколько раз можно неверно ввести код, пока менеджер не заблокируется до reload/перезапуска. */
	public static final int MAX_FAILED_ATTEMPTS = 5;

	private LoaderConfig config;
	private final LongSupplier clockMillis;

	private boolean activated;
	private String activatedBy = "";
	private long activatedAtMillis;
	private int failedAttempts;

	public ActivationManager(LoaderConfig config) {
		this(config, System::currentTimeMillis);
	}

	public ActivationManager(LoaderConfig config, LongSupplier clockMillis) {
		this.config = Objects.requireNonNull(config, "config");
		this.clockMillis = Objects.requireNonNull(clockMillis, "clockMillis");
	}

	public synchronized ActivationResult tryActivate(String candidateCode, String actorName) {
		if (isLocked()) {
			return ActivationResult.LOCKED;
		}
		if (activated) {
			return ActivationResult.ALREADY_ACTIVATED;
		}
		if (codesEqual(candidateCode)) {
			activated = true;
			activatedBy = actorName == null ? "" : actorName;
			activatedAtMillis = clockMillis.getAsLong();
			failedAttempts = 0;
			return ActivationResult.ACTIVATED;
		}
		return registerFailedAttempt();
	}

	public synchronized ActivationResult tryDeactivate(String candidateCode) {
		if (isLocked()) {
			return ActivationResult.LOCKED;
		}
		if (!activated) {
			return ActivationResult.NOT_ACTIVATED;
		}
		if (codesEqual(candidateCode)) {
			activated = false;
			activatedBy = "";
			activatedAtMillis = 0L;
			failedAttempts = 0;
			return ActivationResult.DEACTIVATED;
		}
		return registerFailedAttempt();
	}

	/** Сбрасывает счётчик попыток и блокировку (действие {@code /loader reload}, только OP 4). */
	public synchronized void resetAttempts() {
		failedAttempts = 0;
	}

	/** Подменяет конфиг (после ручной правки файла) и сбрасывает счётчик попыток. */
	public synchronized void reloadConfig(LoaderConfig newConfig) {
		this.config = Objects.requireNonNull(newConfig, "newConfig");
		resetAttempts();
	}

	public synchronized boolean isActivated() {
		return activated;
	}

	/** Работает ли лоадер по факту: либо активация не требуется конфигом, либо она выполнена. */
	public synchronized boolean isEffectivelyActivated() {
		return !config.isRequireActivation() || activated;
	}

	public synchronized boolean isRequireActivation() {
		return config.isRequireActivation();
	}

	public synchronized LoaderConfig getConfig() {
		return config;
	}

	public synchronized String getActivatedBy() {
		return activatedBy;
	}

	public synchronized long getActivatedAtMillis() {
		return activatedAtMillis;
	}

	public synchronized int getFailedAttempts() {
		return failedAttempts;
	}

	public synchronized boolean isLocked() {
		return failedAttempts >= MAX_FAILED_ATTEMPTS;
	}

	private ActivationResult registerFailedAttempt() {
		failedAttempts++;
		return isLocked() ? ActivationResult.LOCKED : ActivationResult.WRONG_CODE;
	}

	/** Сравнение кодов за постоянное время, чтобы код нельзя было подобрать по времени отклика. */
	private boolean codesEqual(String candidateCode) {
		String candidate = candidateCode == null ? "" : candidateCode.trim();
		byte[] expected = config.getActivationCode().getBytes(StandardCharsets.UTF_8);
		byte[] actual = candidate.getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, actual);
	}

	/** Загружает состояние активации из файла; нет файла — остаётся неактивированным. */
	public synchronized void loadState(Path file) throws IOException {
		activated = false;
		activatedBy = "";
		activatedAtMillis = 0L;
		failedAttempts = 0;
		if (!Files.exists(file)) {
			return;
		}
		Properties props = new Properties();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			props.load(reader);
		}
		activated = "true".equalsIgnoreCase(props.getProperty("activated", "false").trim());
		activatedBy = props.getProperty("activatedBy", "");
		activatedAtMillis = parseLong(props.getProperty("activatedAtMillis"), 0L);
		failedAttempts = (int) parseLong(props.getProperty("failedAttempts"), 0L);
	}

	/** Сохраняет состояние активации в файл (родительский каталог создаётся при необходимости). */
	public synchronized void saveState(Path file) throws IOException {
		if (file.getParent() != null) {
			Files.createDirectories(file.getParent());
		}
		try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			writer.write("# VDSLoader server state - НЕ публикуйте этот файл и не выдавайте игрокам!\n");
			writer.write("activated=" + activated + "\n");
			writer.write("activatedBy=" + activatedBy + "\n");
			writer.write("activatedAtMillis=" + activatedAtMillis + "\n");
			writer.write("failedAttempts=" + failedAttempts + "\n");
		}
	}

	private static long parseLong(String value, long fallback) {
		if (value == null) {
			return fallback;
		}
		try {
			return Long.parseLong(value.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
