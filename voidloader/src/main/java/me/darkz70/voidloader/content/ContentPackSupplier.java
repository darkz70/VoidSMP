package me.darkz70.voidloader.content;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.server.packs.OverlayedPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;

/** Vanilla 26.4 pack factory for the in-memory content pack. */
public record ContentPackSupplier(ContentPackData data, ContentPackResources primary)
        implements Pack.ResourcesSupplier {

    @Override
    public PackMetadataResources openMetadata(PackLocationInfo location) {
        return primary;
    }

    @Override
    public Stream<PackResources> openResources(PackLocationInfo location, Pack.Metadata metadata) {
        if (metadata.overlays().isEmpty()) {
            return Stream.of(primary);
        }

        List<PackResources> overlays = new ArrayList<>(metadata.overlays().size());
        for (String overlay : metadata.overlays()) {
            overlays.add(new ContentPackResources(location, data, "overlays/" + overlay));
        }
        return Stream.of(new OverlayedPackResources(primary, overlays));
    }
}
