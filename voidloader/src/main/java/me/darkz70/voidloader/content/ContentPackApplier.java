package me.darkz70.voidloader.content;

import java.util.Optional;
import me.darkz70.voidloader.VoidLoaderMod;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;

/** Applies and removes the session-only content pack on the client thread. */
public final class ContentPackApplier {

    public static final String PACK_ID = "voidloader_server_content";

    private static final PackSource PACK_SOURCE = new PackSource() {
        @Override
        public Component decorate(Component packName) {
            return Component.translatable("pack.nameAndSource", packName, Component.literal("VoidSMP"));
        }

        @Override
        public boolean shouldAddAutomatically() {
            return true;
        }
    };

    private ContentPackApplier() {
    }

    /** Registers the pack as required and reloads client resources. */
    public static boolean apply(Minecraft client, ContentPackData content) {
        try {
            PackLocationInfo info = new PackLocationInfo(
                    PACK_ID,
                    Component.literal("VoidSMP Server Content"),
                    PACK_SOURCE,
                    Optional.empty());

            ContentPackResources resources = new ContentPackResources(info, content);
            Pack pack = Pack.readMetaAndCreate(
                    info,
                    new ContentPackSupplier(content, resources),
                    PackType.CLIENT_RESOURCES,
                    new PackSelectionConfig(true, Pack.Position.TOP, false));

            if (pack == null) {
                throw new IllegalArgumentException("pack.mcmeta is missing or incompatible with Minecraft 26.4");
            }

            ContentPackSource.setPack(pack);
            PackRepository repository = client.getResourcePackRepository();
            repository.reload();
            if (!repository.getAvailableIds().contains(PACK_ID)) {
                throw new IllegalStateException("the client PackRepository did not discover the content pack");
            }

            // Public Minecraft 26.4 method (not the 26.2 reloadResourcePackss name).
            client.reloadResourcePacks();
            VoidLoaderMod.LOGGER.info("VoidLoader: applied {} in-memory content file(s)", content.files().size());
            return true;
        } catch (Exception e) {
            // Also covers a failure after the source was installed or a reload
            // failed halfway through, so no stale pack is left selected.
            clear(client);
            VoidLoaderMod.LOGGER.warn("VoidLoader: could not apply content pack", e);
            return false;
        }
    }

    /** Removes the pack and reloads resources when leaving the server. */
    public static void clear(Minecraft client) {
        PackRepository repository = client.getResourcePackRepository();
        boolean hadPack = ContentPackSource.currentPack() != null
                || repository.getAvailableIds().contains(PACK_ID)
                || repository.getSelectedIds().contains(PACK_ID);
        ContentPackSource.clear();
        if (!hadPack) {
            return;
        }

        try {
            repository.removePack(PACK_ID);
            repository.reload();
            client.reloadResourcePacks();
            VoidLoaderMod.LOGGER.info("VoidLoader: removed session content pack");
        } catch (Exception e) {
            VoidLoaderMod.LOGGER.warn("VoidLoader: could not remove content pack", e);
        }
    }
}
