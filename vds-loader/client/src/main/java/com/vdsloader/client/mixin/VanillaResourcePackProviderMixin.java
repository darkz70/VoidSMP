package com.vdsloader.client.mixin;

import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.vdsloader.client.VDSLoaderClient;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.resource.VanillaResourcePackProvider;

/**
 * Внедряет кастомный зашифрованный пак в список клиентских ресурс-паков.
 *
 * <p>Эффективно работает только на клиентской стороне (проверка
 * {@code FabricLoader.getEnvironmentType() == CLIENT}). Это не доставка пака по сети и
 * не {@code registerBuiltinResourcePack} — это внутренний механизм клиентского мода,
 * который даёт ванильной системе ресурсов расшифрованные bytes вместо шифртекста.
 */
@Mixin(VanillaResourcePackProvider.class)
public class VanillaResourcePackProviderMixin {
	@Inject(method = "register", at = @At("RETURN"))
	private void vdsloader$injectEncryptedPack(Consumer<ResourcePackProfile> consumer, CallbackInfo ci) {
		if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
			VDSLoaderClient.registerEncryptedPack(consumer);
		}
	}
}
