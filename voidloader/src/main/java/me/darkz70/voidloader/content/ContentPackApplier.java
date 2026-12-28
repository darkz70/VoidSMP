package me.darkz70.voidloader.content;

import java.nio.file.Path;
import java.util.Optional;
import me.darkz70.voidloader.VoidLoaderMod;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSelectionConfig;
import net.minecraft.server.packs.repository.PackSource;

/**
 * Применяет доставленный контент-пак к клиенту: регистрирует его в ванильном
 * {@link PackRepository} как обязательный (required) пак и перезагружает
 * ресурсы. При выходе с сервера — убирает.
 * <p>
 * Сам пак — это ресурспак (текстуры/модели/звуки/языки), поэтому его можно
 * менять на сервере без пересборки мода и без выдачи игрокам файлов модов.
 */
public final class ContentPackApplier {

    /** Фиксированный id контент-пака в списке паков клиента. */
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

    /**
     * Добавить и применить контент-пак. Вызывать на клиентском потоке.
     *
     * @return true, если пак успешно зарегистрирован
     */
    public static boolean apply(Minecraft client, Path contentRoot) {
        try {
            PackRepository repository = client.getResourcePackRepository();

            PackLocationInfo info = new PackLocationInfo(
                    PACK_ID,
                    Component.literal("VoidSMP Server Content"),
                    PACK_SOURCE,
                    Optional.empty());

            ContentPackResources resources = new ContentPackResources(info, contentRoot);
            Pack pack = Pack.readMetaAndCreate(
                    info,
                    new ContentPackSupplier(resources),
                    PackType.CLIENT_RESOURCES,
                    new PackSelectionConfig(true, Pack.Position.TOP, false));

            if (pack == null) {
                VoidLoaderMod.LOGGER.warn("VoidLoader: ванильный клиент отклонил контент-пак (pack.mcmeta несовместим?)");
                return false;
            }

            // На случай повторного входа — убираем прежнюю регистрацию, если была.
            repository.sources.removeIf(source -> source instanceof ContentPackSource);
            repository.sources.add(new ContentPackSource(pack));
            repository.reload();

            // Перезагрузка ресурсов — чтобы пак реально применился (аналог F3+T).
            client.reloadResourcePackss();

            VoidLoaderMod.LOGGER.info("VoidLoader: контент-пак применён ({} байт на диске)", contentRoot);
            return true;
        } catch (Exception e) {
            VoidLoaderMod.LOGGER.warn("VoidLoader: не удалось применить контент-пак", e);
            return false;
        }
    }

    /**
     * Убрать контент-пак из клиента. Вызывать на клиентском потоке.
     */
    public static void clear(Minecraft client) {
        try {
            PackRepository repository = client.getResourcePackRepository();
            boolean removed = repository.sources.removeIf(source -> source instanceof ContentPackSource);
            if (removed) {
                repository.reload();
                client.reloadResourcePackss();
                VoidLoaderMod.LOGGER.info("VoidLoader: контент-пак убран (выход с сервера)");
            }
        } catch (Exception e) {
            VoidLoaderMod.LOGGER.warn("VoidLoader: не удалось убрать контент-пак", e);
        }
    }
}
