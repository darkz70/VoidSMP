package com.vdsloader.server.block;

import com.vdsloader.server.VDSLoaderServer;
import com.vdsloader.server.activation.ActivationManager;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Блок «лоадер» — регистрируется только в серверной части VDSLoader.
 *
 * <p>Клиент рисует его по модели/текстуре/blockstate из клиентского мода (один namespace
 * {@code vdsloader}). Без серверной части блок не существует — клиентский мод сам по себе
 * не создаёт предметы и не может их использовать.
 *
 * <p>Механика блока дополнительно заперта серверной активацией (команда {@code /loader <код>},
 * только OP уровня 4): пока владелец сервера не загрузил серверный мод сюда и не активировал
 * его, использование блока ничего не делает. Это и есть управление загрузкой мода на сервере —
 * опубликованный кем-то клиентский JAR сам по себе лоадер не запускает.
 */
public class LoaderBlock extends Block {
	public LoaderBlock(Block.Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
			BlockHitResult hit) {
		ActivationManager activation = VDSLoaderServer.activationManager();
		boolean allowed = activation != null && activation.isEffectivelyActivated();

		if (!world.isClient) {
			if (!allowed) {
				player.sendMessage(Text.literal(
					"VDSLoader не активирован владельцем сервера (/loader <код>, только OP 4 + ник из списка сервера). "
						+ "Лоадер заблокирован до активации на сервере."), false);
			} else {
				world.playSound(null, pos, VDSLoaderServer.LOADER_RUN_SOUND,
					SoundCategory.BLOCKS, 1.0f, 1.0f);
				player.sendMessage(Text.literal("VDSLoader запущен."), false);
			}
		}
		return allowed ? ActionResult.SUCCESS : ActionResult.FAIL;
	}
}
