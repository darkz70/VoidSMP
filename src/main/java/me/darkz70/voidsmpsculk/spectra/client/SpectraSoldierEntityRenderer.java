package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Рендер бойца Спектры: модель игрока + полностью чёрный скин (mojmap, 26.x).
 * Никакого ника над головой у солдат (имя задано только генералу, в сущности).
 */
public class SpectraSoldierEntityRenderer extends LivingEntityRenderer<SpectraSoldierEntity, PlayerModel<SpectraSoldierEntity>> {

    public static final EntityModelLayer MODEL_LAYER =
            new EntityModelLayer(ResourceLocation.fromNamespaceAndPath("voidspectra", "spectra_soldier"), "main");

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("voidspectra", "textures/entity/spectra_soldier.png");

    public SpectraSoldierEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.getPart(MODEL_LAYER), false), 0.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(SpectraSoldierEntity entity) {
        return TEXTURE;
    }
}
