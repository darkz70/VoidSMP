package com.vdsloader.server.command;

import java.io.IOException;
import java.time.Instant;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import com.vdsloader.server.VDSLoaderServer;
import com.vdsloader.server.activation.ActivationManager;
import com.vdsloader.server.activation.ActivationResult;
import com.vdsloader.server.activation.LoaderConfig;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

/**
 * Команда управления серверным модом VDSLoader — «загрузка на сервер под контролем владельца».
 *
 * <p>Управление даётся <b>только никам из серверного конфига</b>
 * ({@code adminUsernames}, по умолчанию {@code darkz42i,verte_vakala}) и только с правом
 * OP уровня {@link #ADMIN_PERMISSION_LEVEL} (4 — максимальный уровень в ваниле): остальные
 * игроки и OP низших уровней команду даже не видят. Консоль сервера ({@code Server}) и RCON
 * управляют всегда — это доверенный доступ владельца к самому серверу, не игрок в игре.
 * Именно владелец с этим правом загружает серверный JAR на сервер и активирует лоадер кодом:
 * {@code /loader 894212042} (сам код задаётся в серверном конфиге, см. {@link LoaderConfig}).
 *
 * <ul>
 *   <li>{@code /loader} — статус активации и подсказки по загрузке модов</li>
 *   <li>{@code /loader <код>} — активировать лоадер</li>
 *   <li>{@code /loader off <код>} — деактивировать лоадер</li>
 *   <li>{@code /loader reload} — перечитать серверный конфиг, сбросить счётчик попыток</li>
 * </ul>
 *
 * <p>Код проверяется только на сервере; клиентскому моду он не отправляется и в нём не хранится.
 */
public final class LoaderCommand {
	/** Требуемый уровень прав: 4 — высший OP в Minecraft. Ниже — лоадером не управляют. */
	public static final int ADMIN_PERMISSION_LEVEL = 4;

	private LoaderCommand() {
	}

	/**
	 * Кому даётся управление модом: игроку — только если его ник в белом списке конфига
	 * ({@code darkz42i}, {@code verte_vakala} по умолчанию) <b>и</b> у него высший OP (4);
	 * консоли сервера и RCON — всегда (доступ к самому серверу). Командным блокам и
	 * функциям без игрока/консоли — никогда.
	 */
	public static boolean isAllowedManager(ServerCommandSource source) {
		if (source == null || !source.hasPermissionLevel(ADMIN_PERMISSION_LEVEL)) {
			return false;
		}
		if (!source.isExecutedByPlayer()) {
			return "Server".equals(source.getName()) || "Rcon".equals(source.getName());
		}
		ActivationManager manager = VDSLoaderServer.activationManager();
		return manager != null && manager.getConfig().isAdminUsername(source.getName());
	}

	/** Регистрирует команду в Fabric API (вызывается из серверного инициализатора мода). */
	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(LiteralArgumentBuilder.<ServerCommandSource>literal("loader")
				.requires(LoaderCommand::isAllowedManager)
				.executes(LoaderCommand::status)
				.then(RequiredArgumentBuilder.<ServerCommandSource, String>argument("code", StringArgumentType.string())
					.executes(LoaderCommand::activate))
				.then(LiteralArgumentBuilder.<ServerCommandSource>literal("status").executes(LoaderCommand::status))
				.then(LiteralArgumentBuilder.<ServerCommandSource>literal("off")
					.then(RequiredArgumentBuilder.<ServerCommandSource, String>argument("code", StringArgumentType.string())
						.executes(LoaderCommand::deactivate)))
				.then(LiteralArgumentBuilder.<ServerCommandSource>literal("reload").executes(LoaderCommand::reload))));
	}

	private static int status(CommandContext<ServerCommandSource> ctx) {
		ActivationManager manager = VDSLoaderServer.activationManager();
		ServerCommandSource source = ctx.getSource();
		if (manager == null) {
			source.sendFeedback(() -> Text.literal("VDSLoader: серверный мод ещё не инициализирован."), false);
			return 0;
		}
		StringBuilder text = new StringBuilder("VDSLoader (сервер): загружен, ");
		if (!manager.isRequireActivation()) {
			text.append("активация отключена в конфиге, лоадер всегда работает.");
		} else if (manager.isActivated()) {
			text.append("активирован");
			if (!manager.getActivatedBy().isBlank()) {
				text.append(" владельцем ").append(manager.getActivatedBy());
			}
			if (manager.getActivatedAtMillis() > 0) {
				text.append(" (").append(Instant.ofEpochMilli(manager.getActivatedAtMillis())).append(")");
			}
			text.append(".");
		} else {
			text.append("НЕ активирован. Активация: /loader <код> (только OP 4, код — в серверном конфиге).");
		}
		text.append(" Управление: ")
			.append(String.join(", ", manager.getConfig().getAdminUsernames()))
			.append(" (OP 4; консоль сервера — всегда).");
		if (manager.isLocked()) {
			text.append(" Подбор кода заблокирован: /loader reload после правки конфига.");
		}
		String message = text.toString();
		source.sendFeedback(() -> Text.literal(message), false);
		return 1;
	}

	private static int activate(CommandContext<ServerCommandSource> ctx) {
		ActivationManager manager = VDSLoaderServer.activationManager();
		ServerCommandSource source = ctx.getSource();
		if (manager == null) {
			source.sendFeedback(() -> Text.literal("VDSLoader: серверный мод ещё не инициализирован."), false);
			return 0;
		}
		String code = StringArgumentType.getString(ctx, "code");
		ActivationResult result = manager.tryActivate(code, source.getName());
		saveState(manager);
		switch (result) {
			case ACTIVATED -> source.sendFeedback(() -> Text.literal(
				"VDSLoader активирован. Лоадер теперь работает на этом сервере."), true);
			case ALREADY_ACTIVATED -> source.sendFeedback(() -> Text.literal(
				"VDSLoader уже активирован."), false);
			case LOCKED -> source.sendFeedback(() -> Text.literal(
				"Неверный код, попытки исчерпаны: активация заблокирована до /loader reload (OP 4)."), false);
			default -> source.sendFeedback(() -> Text.literal(
				"Неверный код активации. Осталось попыток: "
					+ (ActivationManager.MAX_FAILED_ATTEMPTS - manager.getFailedAttempts())
					+ " из " + ActivationManager.MAX_FAILED_ATTEMPTS + "."), false);
		}
		return result == ActivationResult.ACTIVATED || result == ActivationResult.ALREADY_ACTIVATED ? 1 : 0;
	}

	private static int deactivate(CommandContext<ServerCommandSource> ctx) {
		ActivationManager manager = VDSLoaderServer.activationManager();
		ServerCommandSource source = ctx.getSource();
		if (manager == null) {
			source.sendFeedback(() -> Text.literal("VDSLoader: серверный мод ещё не инициализирован."), false);
			return 0;
		}
		String code = StringArgumentType.getString(ctx, "code");
		ActivationResult result = manager.tryDeactivate(code);
		saveState(manager);
		switch (result) {
			case DEACTIVATED -> source.sendFeedback(() -> Text.literal(
				"VDSLoader деактивирован. Лоадер заблокирован до следующей активации."), true);
			case NOT_ACTIVATED -> source.sendFeedback(() -> Text.literal(
				"VDSLoader и так не активирован."), false);
			case LOCKED -> source.sendFeedback(() -> Text.literal(
				"Неверный код, попытки исчерпаны: изменения заблокированы до /loader reload (OP 4)."), false);
			default -> source.sendFeedback(() -> Text.literal(
				"Неверный код. Осталось попыток: "
					+ (ActivationManager.MAX_FAILED_ATTEMPTS - manager.getFailedAttempts())
					+ " из " + ActivationManager.MAX_FAILED_ATTEMPTS + "."), false);
		}
		return result == ActivationResult.DEACTIVATED ? 1 : 0;
	}

	private static int reload(CommandContext<ServerCommandSource> ctx) {
		ActivationManager manager = VDSLoaderServer.activationManager();
		ServerCommandSource source = ctx.getSource();
		if (manager == null || VDSLoaderServer.configPath() == null) {
			source.sendFeedback(() -> Text.literal("VDSLoader: серверный мод ещё не инициализирован."), false);
			return 0;
		}
		try {
			LoaderConfig fresh = LoaderConfig.load(VDSLoaderServer.configPath());
			manager.reloadConfig(fresh);
			saveState(manager);
			source.sendFeedback(() -> Text.literal(
				"VDSLoader: конфиг перечитан, счётчик попыток сброшен. "
					+ "Требуется активация: " + fresh.isRequireActivation() + "."), false);
			return 1;
		} catch (IOException e) {
			VDSLoaderServer.LOGGER.error("[{}] Не удалось перечитать конфиг VDSLoader", VDSLoaderServer.MOD_NAME, e);
			source.sendFeedback(() -> Text.literal("VDSLoader: ошибка чтения конфига, см. лог сервера."), false);
			return 0;
		}
	}

	private static void saveState(ActivationManager manager) {
		if (VDSLoaderServer.statePath() == null) {
			return;
		}
		try {
			manager.saveState(VDSLoaderServer.statePath());
		} catch (IOException e) {
			VDSLoaderServer.LOGGER.error("[{}] Не удалось сохранить состояние активации VDSLoader",
				VDSLoaderServer.MOD_NAME, e);
		}
	}
}
