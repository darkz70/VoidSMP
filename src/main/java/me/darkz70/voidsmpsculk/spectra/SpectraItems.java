package me.darkz70.voidsmpsculk.spectra;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class SpectraItems {

    public static final Identifier POWER_ID = Identifier.of("voidspectra", "spectra_power");

    public static final Item SPECTRA_POWER = new SpectraPowerItem(
            new Item.Settings()
                    .maxCount(1)
                    .registryKey(RegistryKey.of(RegistryKeys.ITEM, POWER_ID))
    );

    private SpectraItems() {}

    public static void register() {
        Registry.register(Registries.ITEM, POWER_ID, SPECTRA_POWER);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT)
                .register(entries -> entries.add(SPECTRA_POWER));
    }
}
