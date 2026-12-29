package com.vdsloader.server.activation;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Конфигурация серверной части VDSLoader ({@code config/vdsloader-server.properties}).
 *
 * <p>Файл конфигурации живёт <b>только на сервере</b>: он создаётся при первом запуске,
 * кладётся рядом с серверным JAR и никогда не выдаётся игрокам. Именно здесь владелец
 * сервера может сменить код активации (команда {@code /loader <код>}) — в коде клиента
 * этого кода нет вообще, проверка выполняется исключительно на сервере.
 *
 * <p>Класс намеренно не зависит от Minecraft/Fabric, чтобы его можно было покрыть
 * обычными unit-тестами.
 */
public final class LoaderConfig {
	/** Код активации по умолчанию (если файл ещё не создан или код в нём пустой). */
	public static final String DEFAULT_ACTIVATION_CODE = "894212042";

	private final String activationCode;
	private final boolean requireActivation;

	public LoaderConfig(String activationCode, boolean requireActivation) {
		this.activationCode = (activationCode == null || activationCode.isBlank())
				? DEFAULT_ACTIVATION_CODE
				: activationCode.trim();
		this.requireActivation = requireActivation;
	}

	/** Конфигурация по умолчанию: код задан владельцем, активация требуется. */
	public static LoaderConfig defaults() {
		return new LoaderConfig(DEFAULT_ACTIVATION_CODE, true);
	}

	/**
	 * Загружает конфигурацию из файла. Если файла нет — создаёт его с значениями по
	 * умолчанию (и комментарием-предупреждением не публиковать файл) и возвращает их.
	 */
	public static LoaderConfig load(Path file) throws IOException {
		if (!Files.exists(file)) {
			LoaderConfig defaults = defaults();
			defaults.save(file);
			return defaults;
		}
		Properties props = new Properties();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			props.load(reader);
		}
		String code = props.getProperty("activationCode", DEFAULT_ACTIVATION_CODE);
		boolean require = !"false".equalsIgnoreCase(props.getProperty("requireActivation", "true").trim());
		return new LoaderConfig(code, require);
	}

	/** Сохраняет конфигурацию в файл (родительский каталог создаётся при необходимости). */
	public void save(Path file) throws IOException {
		if (file.getParent() != null) {
			Files.createDirectories(file.getParent());
		}
		try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			writer.write("# VDSLoader (server) - НЕ публикуйте этот файл и не выдавайте игрокам!\n");
			writer.write("# Код активации для команды /loader <код>. Смените значение на свой,\n");
			writer.write("# затем выполните /loader reload на сервере.\n");
			writer.write("activationCode=" + activationCode + "\n");
			writer.write("# true = блок работает только после /loader <код>, false = всегда работает\n");
			writer.write("requireActivation=" + requireActivation + "\n");
		}
	}

	public String getActivationCode() {
		return activationCode;
	}

	public boolean isRequireActivation() {
		return requireActivation;
	}
}
