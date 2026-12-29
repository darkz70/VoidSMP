package com.vdsloader.server;

import java.io.IOException;
import java.nio.file.Path;

import com.vdsloader.server.activation.ActivationManager;
import com.vdsloader.server.activation.LoaderConfig;
import com.vdsloader.server.block.LoaderBlock;
import com.vdsloader.server.command.LoaderCommand;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Серверная часть мода VDSLoader (Fabric, Minecraft 1.21.1).
 *
 * <p>Содержит всю <b>игровую логику</b>: регистрацию блоков/предметов, механики, крафты,
 * выдачу предметов, генерацию, триггеры событий. Файл этого мода лежит только на сервере
 * и <b>никогда не выдается игрокам</b> — у них физически нет кода, который можно
 * запустить или опубликовать.
 *
 * <p>Здесь нет клиентского контента (модели/текстуры/звуки/партиклы/GUI) — он есть только
 * в отдельном клиентском моде VDSLoader. Обе части используют один namespace
 * {@code vdsloader}, поэтому клиентская модель/текстура отрисовывают серверный блок.
 *
 * <p>Без серверной части клиентский мод ничего не делает: блок/предмет не регистрируется,
 * нельзя ни получить, ни поставить, мобы не призываются — в одиночной игре или при выкладке
 * клиентского мода без сервера ничего не происходит.
 */
public class VDSLoaderServer implements DedicatedServerModInitializer {
	/** Namespace идентификаторов (блоки/предметы/данные). Совпадает с клиентской частью. */
	public static final String MODID = "vdsloader";
	public static final String MOD_NAME = "VDSLoader (сервер)";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

	/** Серверный блок. Клиент рисует его по модели/текстуре из клиентского мода. */
	public static final Block LOADER_BLOCK = registerBlock("loader_block",
			new LoaderBlock(Block.Settings.create()
					.strength(3.5f, 3.5f)
					.sounds(BlockSoundGroup.METAL)));

	/** Звук запуска лоадера; файл звука лежит в зашифрованном клиентском моде. */
	public static final SoundEvent LOADER_RUN_SOUND = Registry.register(Registries.SOUND_EVENT,
			Identifier.of(MODID, "loader_run"), SoundEvent.of(Identifier.of(MODID, "loader_run")));

	private static ActivationManager activationManager;
	private static Path configPath;
	private static Path statePath;

	/** Менеджер активации (null до инициализации на сервере). */
	public static ActivationManager activationManager() {
		return activationManager;
	}

	/** Путь к серверному конфигу (код активации); null до инициализации. */
	public static Path configPath() {
		return configPath;
	}

	/** Путь к состоянию активации; null до инициализации. */
	public static Path statePath() {
		return statePath;
	}

	@Override
	public void onInitializeServer() {
		initActivation();

		// Все механики остаются на сервере. Клиентскому моду ничего не нужно «отдавать»:
		// он сам содержит контент для отрисовки по совпадающему namespace.
		ServerPlayerEvents.JOIN.register(player ->
				LOGGER.info("[{}] {} присоединился к серверу VDSLoader",
						MOD_NAME, player.getName().getString()));

		LoaderCommand.register();

		LOGGER.info("[{}] загружен. Игровая механика активна только на сервере.", MOD_NAME);
		if (activationManager != null && !activationManager.isEffectivelyActivated()) {
			LOGGER.warn("[{}] Лоадер НЕ активирован. Управление (OP 4 + ник из adminUsernames): /loader <код> "
					+ "(код — в {}, сменить код: правка файла + /loader reload). "
					+ "Серверный JAR лежит только в mods/ этого сервера, игрокам выдаётся "
					+ "только клиентский JAR.", MOD_NAME, configPath);
		}
	}

	/**
	 * Загружает серверный конфиг и состояние активации из {@code config/} рядом с сервером.
	 * Файлы создаются при первом запуске и никогда не выдаются игрокам: украденный клиентский
	 * мод без серверного JAR, этого конфига и команды владельца лоадер не включит.
	 */
	private void initActivation() {
		configPath = FabricLoader.getInstance().getConfigDir().resolve("vdsloader-server.properties");
		statePath = FabricLoader.getInstance().getConfigDir().resolve("vdsloader-state.properties");
		try {
			activationManager = new ActivationManager(LoaderConfig.load(configPath));
			activationManager.loadState(statePath);
		} catch (IOException e) {
			LOGGER.error("[{}] Не удалось загрузить конфиг/состояние VDSLoader из {}",
					MOD_NAME, configPath, e);
			activationManager = new ActivationManager(LoaderConfig.defaults());
		}
	}

	/** Регистрирует блок и соответствующий предмет (серверная логика). */
	private static Block registerBlock(String id, Block block) {
		Registry.register(Registries.BLOCK, Identifier.of(MODID, id), block);
		Registry.register(Registries.ITEM, Identifier.of(MODID, id), new BlockItem(block, new Item.Settings()));
		return block;
	}
}
