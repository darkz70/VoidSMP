package me.darkz70.voidsmpsculk.spectra;

import net.minecraft.client.item.TooltipType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.List;

/**
 * «Власть Спектры» — предмет-триггер. Меню открывается по G (клиентский биндинг);
 * пока предмет в инвентаре, сервер держит дебаффы владельца.
 */
public class SpectraPowerItem extends Item {

    public SpectraPowerItem(Settings settings) {
        super(settings);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("spectra.power.lore1"));
        tooltip.add(Text.translatable("spectra.power.lore2"));
        tooltip.add(Text.translatable("spectra.power.lore3"));
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }
}
