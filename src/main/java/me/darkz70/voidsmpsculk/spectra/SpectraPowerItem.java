package me.darkz70.voidsmpsculk.spectra;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * «Власть Спектры» — предмет-триггер. Меню открывается по G (клиентский биндинг);
 * пока предмет в инвентаре, сервер держит дебаффы владельца.
 * Имена — официальные Mojang (mojmap), как требует Minecraft 26.x без Yarn.
 */
public class SpectraPowerItem extends Item {

    public SpectraPowerItem(Properties properties) {
        super(properties);
    }

    // 26.4: appendHoverText(stack, context, display, consumer, flag) — подтверждён javap CI.
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("spectra.power.lore1"));
        tooltip.accept(Component.translatable("spectra.power.lore2"));
        tooltip.accept(Component.translatable("spectra.power.lore3"));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
