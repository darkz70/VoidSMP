package me.darkz70.voidsmpsculk.spectra.entity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class SpectraEntities {

    public static final ResourceLocation SOLDIER_ID = ResourceLocation.fromNamespaceAndPath("voidspectra", "spectra_soldier");

    public static final EntityType<SpectraSoldierEntity> SPECTRA_SOLDIER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            SOLDIER_ID,
            EntityType.Builder.of(SpectraSoldierEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, SOLDIER_ID))
    );

    private SpectraEntities() {}

    public static void register() {
        // Регистрация типа происходит в момент инициализации этого класса.
    }
}
