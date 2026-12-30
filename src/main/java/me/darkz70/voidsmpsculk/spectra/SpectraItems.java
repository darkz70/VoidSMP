package me.darkz70.voidsmpsculk.spectra;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class SpectraItems {

    public static final ResourceLocation POWER_ID = ResourceLocation.fromNamespaceAndPath("voidspectra", "spectra_power");

    public static final Item SPECTRA_POWER = new SpectraPowerItem(
            new Item.Properties()
                    .stacksTo(1)
                    .setId(ResourceKey.create(Registries.ITEM, POWER_ID))
    );

    private SpectraItems() {}

    public static void register() {
        Registry.register(BuiltInRegistries.ITEM, POWER_ID, SPECTRA_POWER);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries -> entries.add(SPECTRA_POWER));
    }
}
