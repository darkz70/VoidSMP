package me.darkz70.voidsmpsculk.spectra.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class SpectraEntities {

    public static final Identifier SOLDIER_ID = Identifier.of("voidspectra", "spectra_soldier");

    public static final EntityType<SpectraSoldierEntity> SPECTRA_SOLDIER = Registry.register(
            Registries.ENTITY_TYPE,
            SOLDIER_ID,
            EntityType.Builder.create(SpectraSoldierEntity::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.8f)
                    .trackedUpdateRate(10)
                    .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, SOLDIER_ID))
    );

    private SpectraEntities() {}

    public static void register() {
        // Регистрация типа происходит в момент инициализации этого класса.
    }
}
