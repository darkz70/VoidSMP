package com.vdsloader.server.activation;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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

	/**
	 * Ники, которым даётся управление модом (команда {@code /loader}), по умолчанию.
	 * Игрок управляет модом, только если его ник в этом списке и у него высший OP (4);
	 * список можно менять в серверном конфиге без пересборки мода.
	 */
	public static final List<String> DEFAULT_ADMIN_USERNAMES = List.of("darkz42i", "verte_vakala");

	private final String activationCode;
	private final boolean requireActivation;
	private final List<String> adminUsernames;

	public LoaderConfig(String activationCode, boolean requireActivation) {
		this(activationCode, requireActivation, DEFAULT_ADMIN_USERNAMES);
	}

	public LoaderConfig(String activationCode, boolean requireActivation, List<String> adminUsernames) {
		this.activationCode = (activationCode == null || activationCode.isBlank())
				? DEFAULT_ACTIVATION_CODE
				: activationCode.trim();
		this.requireActivation = requireActivation;
		this.adminUsernames = normalizeAdmins(adminUsernames);
	}

	/** Конфигурация по умолчанию: код задан владельцем, активация требуется. */
	public static LoaderConfig defaults() {
		return new LoaderConfig(DEFAULT_ACTIVATION_CODE, true, DEFAULT_ADMIN_USERNAMES);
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
		// Старые конфиги без этого ключа получают список по умолчанию из двух ников.
		List<String> admins = parseAdminUsernames(
				props.getProperty("adminUsernames", String.join(",", DEFAULT_ADMIN_USERNAMES)));
		return new LoaderConfig(code, require, admins);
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
			writer.write("# Никам отсюда даётся управление /loader (плюс нужен OP уровня 4). Через запятую.\n");
			writer.write("adminUsernames=" + String.join(",", adminUsernames) + "\n");
		}
	}

	public String getActivationCode() {
		return activationCode;
	}

	public boolean isRequireActivation() {
		return requireActivation;
	}

	/** Ники управляющих (/loader); список из конфига, в исходном регистре. */
	public List<String> getAdminUsernames() {
		return adminUsernames;
	}

	/** Даётся ли этому нику управление модом (сравнение без учёта регистра). */
	public boolean isAdminUsername(String username) {
		if (username == null || username.isBlank()) {
			return false;
		}
		String candidate = username.trim();
		return adminUsernames.stream().anyMatch(admin -> admin.equalsIgnoreCase(candidate));
	}

	private static List<String> normalizeAdmins(List<String> admins) {
		if (admins == null || admins.isEmpty()) {
			return DEFAULT_ADMIN_USERNAMES;
		}
		List<String> result = new ArrayList<>();
		for (String admin : admins) {
			if (admin != null && !admin.isBlank()) {
				result.add(admin.trim());
			}
		}
		return result.isEmpty() ? DEFAULT_ADMIN_USERNAMES : List.copyOf(result);
	}

	private static List<String> parseAdminUsernames(String raw) {
		if (raw == null || raw.isBlank()) {
			return DEFAULT_ADMIN_USERNAMES;
		}
		return normalizeAdmins(List.of(raw.split(",")));
	}
}
