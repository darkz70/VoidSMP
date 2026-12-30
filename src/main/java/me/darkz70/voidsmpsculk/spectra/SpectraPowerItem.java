package me.darkz70.voidsmpsculk.spectra;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * «Власть Спектры» — предмет-триггер. Меню открывается по G (клиентский биндинг);
 * пока предмет в инвентаре, сервер держит дебаффы владельца.
 * Имена — официальные Mojang (mojmap), как требует Minecraft 26.x без Yarn.
 */
public class SpectraPowerItem extends Item {

    public SpectraPowerItem(Properties properties) {
        super(properties);
    }

    // TODO 26.4: Item.appendHoverText изменил сигнатуру — метод пока без @Override (уточняется по javap CI).
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("spectra.power.lore1"));
        tooltip.add(Component.translatable("spectra.power.lore2"));
        tooltip.add(Component.translatable("spectra.power.lore3"));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
