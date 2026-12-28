package me.darkz70.voidloader.content;

import java.util.function.Consumer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.RepositorySource;

/**
 * Источник паков клиента, который отдаёт ровно один наш контент-пак — тот,
 * что был доставлен с сервера. Нужен, чтобы ванильный {@code PackRepository}
 * увидел пак и применил его при перезагрузке ресурсов.
 */
public final class ContentPackSource implements RepositorySource {

    private final Pack pack;

    public ContentPackSource(Pack pack) {
        this.pack = pack;
    }

    @Override
    public void loadPacks(Consumer<Pack> consumer) {
        consumer.accept(pack);
    }
}
