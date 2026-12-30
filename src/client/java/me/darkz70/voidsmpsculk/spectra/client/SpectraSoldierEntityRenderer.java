package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/**
 * Рендер бойца Спектры (26.4, state-based API): модель игрока + чёрный скин.
 * Ника (кроме генерала) нет: имя задано только генералу в сущности.
 */
public class SpectraSoldierEntityRenderer extends LivingEntityRenderer<SpectraSoldierEntity, AvatarRenderState, PlayerModel> {

    public static final ModelLayerLocation MODEL_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath("voidspectra", "spectra_soldier"), "main");

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("voidspectra", "textures/entity/spectra_soldier.png");

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    public SpectraSoldierEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(MODEL_LAYER), false), 0.5f);
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(SpectraSoldierEntity entity, AvatarRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
    }
}
