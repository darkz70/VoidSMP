package com.vdsloader.server.block;

import net.minecraft.block.Block;

/**
 * Блок «лоадер» — регистрируется только в серверной части VDSLoader.
 *
 * <p>Клиент рисует его по модели/текстуре/blockstate из клиентского мода (один namespace
 * {@code vdsloader}). Без серверной части блок не существует — клиентский мод сам по себе
 * не создаёт предметы и не может их использовать.
 */
public class LoaderBlock extends Block {
	public LoaderBlock(Block.Settings settings) {
		super(settings);
	}
}
