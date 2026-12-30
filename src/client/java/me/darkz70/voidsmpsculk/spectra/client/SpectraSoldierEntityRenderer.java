package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Рендер бойца Спектры (26.4, state-based API): модель игрока + чёрный скин.
 * Обычные бойцы — полностью чёрные; НПЦ-тело владельца в РТС — с настоящим скином игрока.
 */
public class SpectraSoldierEntityRenderer extends LivingEntityRenderer<SpectraSoldierEntity, AvatarRenderState, PlayerModel> {

    public static final ModelLayerLocation MODEL_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath("voidspectra", "spectra_soldier"), "main");

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("voidspectra", "textures/entity/spectra_soldier.png");

    private static final ClientAsset.Texture DARK_SKIN = new ClientAsset.Texture() {
        @Override
        public Identifier id() {
            return TEXTURE;
        }

        @Override
        public Identifier texturePath() {
            return TEXTURE;
        }
    };

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    public SpectraSoldierEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(bakeSoldier(context), false), 0.5f);
        // Отображение брони (алмаз/незерит из экипировки): ванильный слой поверх модели игрока.
        // Экипировка уже лежит в слотах entity (applyTierEquipment) и в поля стейта её кладёт super.extractRenderState.
        try {
            ArmorModelSet<PlayerModel> armorSet = ArmorModelSet.bake(
                    ModelLayers.PLAYER_ARMOR, context.getModelSet(),
                    part -> new PlayerModel(part, false));
            addLayer(new HumanoidArmorLayer<>(this, armorSet, context.getEquipmentRenderer()));
        } catch (Throwable ignored) {
            // без слоя боец просто без визуальной брони — рендерер не должен падать
        }
    }

    /** bakeLayer может упасть при загрузке мира (слой ещё не в EntityModelSet) — тогда печём меш напрямую. */
    private static ModelPart bakeSoldier(EntityRendererProvider.Context context) {
        try {
            return context.bakeLayer(MODEL_LAYER);
        } catch (Throwable t) {
            return LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot();
        }
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        if (state.skin != null && state.skin.body() != null) {
            Identifier p = state.skin.body().texturePath();
            if (p != null && !p.equals(TEXTURE)) return p;
        }
        return TEXTURE;
    }

    @Override
    public void extractRenderState(SpectraSoldierEntity entity, AvatarRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        PlayerSkin skin = entity.getOwnerBodyUuid() != null ? skinOf(entity.getOwnerBodyUuid()) : null;
        state.skin = skin != null ? skin : new PlayerSkin(DARK_SKIN, null, null, PlayerModelType.WIDE, false);
    }

    /** Настоящий скин игрока для НПЦ-тела в РТС (по UUID владельца). */
    private static PlayerSkin skinOf(java.util.UUID uuid) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) return null;
            if (mc.player != null && uuid.equals(mc.player.getUUID())) return mc.player.getSkin();
            if (mc.level == null) return null;
            if (mc.level.getPlayerByUUID(uuid) instanceof AbstractClientPlayer acp) {
                return acp.getSkin();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
