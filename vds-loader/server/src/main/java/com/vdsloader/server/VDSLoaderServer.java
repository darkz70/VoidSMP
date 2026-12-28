package com.vdsloader.server;

import com.vdsloader.server.block.LoaderBlock;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.ServerPlayerEvents;

import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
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
public class VDSLoaderServer implements ModInitializer {
	/** Namespace идентификаторов (блоки/предметы/данные). Совпадает с клиентской частью. */
	public static final String MODID = "vdsloader";
	public static final String MOD_NAME = "VDSLoader (сервер)";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

	/** Серверный блок. Клиент рисует его по модели/текстуре из клиентского мода. */
	public static final Block LOADER_BLOCK = registerBlock("loader_block",
			new LoaderBlock(Block.Settings.create()
					.mapColor(MapColor.STONE)
					.strength(3.5f, 3.5f)
					.sounds(BlockSoundGroup.METAL)));

	@Override
	public void onInitialize() {
		// Все механики остаются на сервере. Клиентскому моду ничего не нужно «отдавать»:
		// он сам содержит контент для отрисовки по совпадающему namespace.
		ServerPlayerEvents.JOIN.register(player ->
				LOGGER.info("[{}] {} присоединился к серверу VDSLoader",
						MOD_NAME, player.getName().getString()));

		LOGGER.info("[{}] загружен. Игровая механика активна только на сервере.", MOD_NAME);
	}

	/** Регистрирует блок и соответствующий предмет (серверная логика). */
	private static Block registerBlock(String id, Block block) {
		Registry.register(Registries.BLOCK, Identifier.of(MODID, id), block);
		Registry.register(Registries.ITEM, Identifier.of(MODID, id), new BlockItem(block, new Item.Settings()));
		return block;
	}
}
