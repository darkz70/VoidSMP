package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;

/**
 * Рендер бойца Спектры: обычная модель игрока + полностью чёрный скин.
 * Никакого ника над головой у солдат (имя задано только генералу, в сущности).
 */
public class SpectraSoldierEntityRenderer extends LivingEntityRenderer<SpectraSoldierEntity, PlayerEntityModel<SpectraSoldierEntity>> {

    public static final EntityModelLayer MODEL_LAYER =
            new EntityModelLayer(Identifier.of("voidspectra", "spectra_soldier"), "main");

    private static final Identifier TEXTURE =
            Identifier.of("voidspectra", "textures/entity/spectra_soldier.png");

    public SpectraSoldierEntityRenderer(EntityRendererFactory.Context context) {
        super(context, new PlayerEntityModel<>(context.getPart(MODEL_LAYER), false), 0.5f);
    }

    @Override
    public Identifier getTexture(SpectraSoldierEntity entity) {
        return TEXTURE;
    }
}
