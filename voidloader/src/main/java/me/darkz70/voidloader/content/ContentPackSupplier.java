package me.darkz70.voidloader.content;

import java.util.stream.Stream;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;

/**
 * Фабрика ресурсов для ванильного {@link Pack}: отдаёт наш
 * {@link ContentPackResources}, читающий распакованный контент-пак.
 */
public record ContentPackSupplier(ContentPackResources resources) implements Pack.ResourcesSupplier {

    @Override
    public PackMetadataResources openMetadata(PackLocationInfo location) {
        return resources;
    }

    @Override
    public Stream<PackResources> openResources(PackLocationInfo location, Pack.Metadata metadata) {
        return Stream.of(resources);
    }
}
