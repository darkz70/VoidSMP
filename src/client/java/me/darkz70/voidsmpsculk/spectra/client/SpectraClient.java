package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraBaseScreen;
import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraMainMenuScreen;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.resources.Identifier;

/**
 * Клиент (mojmap, 26.x): клавиша G открывает меню, WASD двигает РТС-виду, рендер бойцов.
 */
public class SpectraClient implements ClientModInitializer {

    public static KeyMapping openMenuKey;

    @Override
    public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(
                SpectraSoldierEntityRenderer.MODEL_LAYER,
                () -> PlayerModel.createMesh(ModelPart.CubeDeformation.NONE, false));
        EntityRendererRegistry.register(SpectraEntities.SPECTRA_SOLDIER, SpectraSoldierEntityRenderer::new);

        // 26.4: KeyBindingHelper и LWJGL отсутствуют — KeyMapping сам регистрируется в конструкторе;
        // код клавиши берём через InputConstants.getKey("key.keyboard.g").
        openMenuKey = new KeyMapping(
                "key.voidspectra.open_menu",
                InputConstants.getKey("key.keyboard.g").getValue(),
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("voidspectra", "spectra")));

        ClientPlayNetworking.registerGlobalReceiver(
                SpectraPayloads.MenuSnapshotPayload.TYPE,
                (payload, context) -> context.client().execute(() -> handleSnapshot(payload.snapshot())));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            while (openMenuKey.consumeClick()) {
                ClientPlayNetworking.send(new SpectraPayloads.MenuActionPayload("open_menu"));
            }

            if (SpectraClientState.rtsActive && client.screen == null) {
                tickRtsCameraInput(client);
            }
        });
    }

    private static void handleSnapshot(SpectraSnapshot snapshot) {
        SpectraClientState.applySnapshot(snapshot);
        Minecraft client = Minecraft.getInstance();
        if (client == null) return;
        if (snapshot.openMain) {
            client.setScreen(new SpectraMainMenuScreen(snapshot));
        } else if (client.screen instanceof SpectraBaseScreen base) {
            base.setSnapshot(snapshot);
        }
    }

    /** WASD — горизонталь (±50), пробел вверх / shift или C вниз (±7) относительно тела. */
    private static void tickRtsCameraInput(Minecraft client) {
        long handle = client.getWindow().getWindow();
        double yaw = Math.toRadians(client.player.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);          // вперёд
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);         // вправо
        double step = 1.0;

        if (InputConstants.isKeyPressed(handle, GLFW.GLFW_KEY_W)) { SpectraClientState.offsetX += fx * step; SpectraClientState.offsetZ += fz * step; }
        if (InputConstants.isKeyPressed(handle, GLFW.GLFW_KEY_S)) { SpectraClientState.offsetX -= fx * step; SpectraClientState.offsetZ -= fz * step; }
        if (InputConstants.isKeyPressed(handle, GLFW.GLFW_KEY_D)) { SpectraClientState.offsetX += rx * step; SpectraClientState.offsetZ += rz * step; }
        if (InputConstants.isKeyPressed(handle, GLFW.GLFW_KEY_A)) { SpectraClientState.offsetX -= rx * step; SpectraClientState.offsetZ -= rz * step; }
        if (InputConstants.isKeyPressed(handle, GLFW.GLFW_KEY_SPACE)) SpectraClientState.offsetY += step * 0.5;
        if (InputConstants.isKeyPressed(handle, GLFW.GLFW_KEY_LEFT_SHIFT) || InputConstants.isKeyPressed(handle, GLFW.GLFW_KEY_C)) {
            SpectraClientState.offsetY -= step * 0.5;
        }
        SpectraClientState.clampOffset();
    }
}
