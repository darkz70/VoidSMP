package me.darkz70.voidloader.mixin;

import java.util.LinkedHashSet;
import java.util.Set;
import me.darkz70.voidloader.content.ContentPackSource;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.RepositorySource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the session source only to the client resource-pack repository. */
@Mixin(PackRepository.class)
public abstract class PackRepositoryMixin {

    @Shadow
    @Final
    @Mutable
    public Set<RepositorySource> sources;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void voidloader$addContentSource(RepositorySource[] sources, CallbackInfo ci) {
        boolean clientRepository = false;
        for (RepositorySource source : this.sources) {
            if (source instanceof ClientPackSource) {
                clientRepository = true;
                break;
            }
        }
        if (!clientRepository) {
            return;
        }

        // Fabric's own repository mixin also makes this set mutable. Copying
        // here keeps this mixin safe regardless of mixin application order.
        this.sources = new LinkedHashSet<>(this.sources);
        this.sources.add(new ContentPackSource());
    }
}
