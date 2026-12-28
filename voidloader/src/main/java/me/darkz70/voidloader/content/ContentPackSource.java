package me.darkz70.voidloader.content;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.RepositorySource;

/**
 * Repository source whose pack exists only while a allowed server session is
 * active. The source itself is installed by the client PackRepository mixin.
 */
public final class ContentPackSource implements RepositorySource {

    private static final AtomicReference<Pack> CURRENT_PACK = new AtomicReference<>();

    public static void setPack(Pack pack) {
        CURRENT_PACK.set(pack);
    }

    public static Pack currentPack() {
        return CURRENT_PACK.get();
    }

    public static void clear() {
        CURRENT_PACK.set(null);
    }

    @Override
    public void loadPacks(Consumer<Pack> consumer) {
        Pack pack = CURRENT_PACK.get();
        if (pack != null) {
            consumer.accept(pack);
        }
    }
}
