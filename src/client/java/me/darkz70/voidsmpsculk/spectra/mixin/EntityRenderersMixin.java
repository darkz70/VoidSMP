package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraSoldierEntityRenderer;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * Регистрация рендерера бойца (26.4): Fabric EntityRendererRegistry удалён,
 * а ванильный EntityRenderers.register приватный — добавляем свою запись
 * в карту, которую createEntityRenderers возвращает диспетчеру.
 */
@Mixin(EntityRenderers.class)
public abstract class EntityRenderersMixin {

    @Inject(method = "createEntityRenderers", at = @At("RETURN"), cancellable = true)
    private static void voidspectra$registerSoldier(
            EntityRendererProvider.Context context,
            CallbackInfoReturnable<Map<EntityType<?>, EntityRenderer<?, ?>>> cir) {
        try {
            Map<EntityType<?>, EntityRenderer<?, ?>> copy = new HashMap<>(cir.getReturnValue());
            copy.put(SpectraEntities.SPECTRA_SOLDIER, new SpectraSoldierEntityRenderer(context));
            cir.setReturnValue(copy);
        } catch (Throwable t) {
            // Рендерер не встал — игра продолжается без него, а не крашится при входе в мир.
            System.err.println("[VoidSpectra] soldier renderer registration failed: " + t);
        }
    }
}
