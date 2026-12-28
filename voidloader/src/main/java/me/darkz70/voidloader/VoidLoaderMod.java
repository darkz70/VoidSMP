package me.darkz70.voidloader;

import me.darkz70.voidloader.config.VoidLoaderConfig;
import net.fabricmc.api.ModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * VoidLoader — Fabric-мод (только клиент): автодоставка контента сервера.
 * <p>
 * Сам мод не содержит ни текстур, ни моделей, ни данных «модов» — это только
 * загрузчик. При входе на сервер из белого списка он забирает по сети
 * контент-пак (ресурспак: текстуры/модели/звуки/языки), применяет его в текущем
 * сеансе и убирает при выходе. В одиночной игре и на чужих серверах контент не
 * загружается вообще.
 */
public final class VoidLoaderMod implements ModInitializer {

    public static final String MOD_ID = "voidloader";

    public static final Logger LOGGER = LogManager.getLogger("VoidLoader");

    @Override
    public void onInitialize() {
        VoidLoaderConfig.load();
        LOGGER.info("VoidLoader инициализирован. Контент будет загружаться только на серверах из белого списка.");
    }
}
