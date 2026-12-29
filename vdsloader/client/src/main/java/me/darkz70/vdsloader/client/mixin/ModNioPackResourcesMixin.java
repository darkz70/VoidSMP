package me.darkz70.vdsloader.client.mixin;

import java.io.InputStream;
import me.darkz70.vdsloader.client.EncryptedResources;
import me.darkz70.vdsloader.client.VDSLoaderClientMod;
import net.fabricmc.fabric.impl.resource.pack.ModNioPackResources;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Decrypts only resources belonging to the VDSLoader client mod. */
@Mixin(ModNioPackResources.class)
public abstract class ModNioPackResourcesMixin {

    @Shadow
    @Final
    private ModContainer mod;

    @Unique
    private boolean vdsloader$isOwnMod() {
        return VDSLoaderClientMod.MOD_ID.equals(this.mod.getMetadata().getId());
    }

    @Inject(method = "getRootResource", at = @At("RETURN"), cancellable = true)
    private void vdsloader$decryptRoot(
            String[] pathSegments,
            CallbackInfoReturnable<IoSupplier<InputStream>> cir) {
        if (vdsloader$isOwnMod()) {
            cir.setReturnValue(EncryptedResources.wrap(cir.getReturnValue()));
        }
    }

    @Inject(method = "getResource", at = @At("RETURN"), cancellable = true)
    private void vdsloader$decryptResource(
            PackType type,
            Identifier id,
            CallbackInfoReturnable<IoSupplier<InputStream>> cir) {
        if (vdsloader$isOwnMod()) {
            cir.setReturnValue(EncryptedResources.wrap(cir.getReturnValue()));
        }
    }

    /** listResources uses an anonymous visitor, so wrap its argument at HEAD. */
    @ModifyVariable(
            method = "listResources",
            at = @At("HEAD"),
            argsOnly = true,
            name = "visitor")
    private PackResources.ResourceOutput vdsloader$decryptListed(
            PackResources.ResourceOutput visitor) {
        if (!vdsloader$isOwnMod()) {
            return visitor;
        }
        return (identifier, supplier) ->
                visitor.accept(identifier, EncryptedResources.wrap(supplier));
    }
}
