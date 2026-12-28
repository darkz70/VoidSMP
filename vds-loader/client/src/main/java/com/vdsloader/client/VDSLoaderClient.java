package com.vdsloader.client;

import java.util.function.Consumer;

import com.vdsloader.client.encryption.EncryptedResourcePack;

import net.fabricmc.api.ClientModInitializer;

import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.resource.ResourcePackPosition;
import net.minecraft.resource.ResourceType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Клиентская часть мода VDSLoader (Fabric, Minecraft 1.21.1).
 *
 * <p>Содержит <b>только контент</b>: 3D-модели, текстуры, звуки, партиклы, кастомные
 * экраны (GUI). Здесь <b>нет игровой логики</b>: не регистрируются блоки/предметы, нет
 * механик, крафтов, выдачи или призыва моба. Все идентификаторы ({@code vdsloader:...})
 * совпадают с серверной частью, поэтому контент отрисовывает серверные объекты.
 *
 * <p>Клиентский контент зашифрован (AES-256-GCM) и расшифровывается «на лету»
 * через {@link EncryptedResourcePack}, внедрённый миксином. Открыв JAR, игрок видит
 * только шифртекст — текстуры и модели не извлекаются прямо.
 *
 * <p>Этот мод выдается контент-мейкерам / игрокам. Если он попадет в одиночный мир или
 * будет выложен подписчикам без серверной части — попытка использовать предмет или
 * призвать моба ничего не произведет, так как серверная часть отсутствует.
 */
public class VDSLoaderClient implements ClientModInitializer {
	public static final String MOD_NAME = "VDSLoader (клиент)";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

	private static EncryptedResourcePack encryptedPack;

	@Override
	public void onInitializeClient() {
		// Только клиентская инициализация: рендеринг, GUI, партиклы.
		// Игровой логики здесь нет — она живёт исключительно в серверной части.
		LOGGER.info("[{}] загружен. Контент (модели/текстуры/звуки/GUI) готов к отрисовке.",
				MOD_NAME);
	}

	/** Внедряет зашифрованный пак в список клиентских ресурсов (вызывается миксином). */
	public static void registerEncryptedPack(Consumer<ResourcePackProfile> consumer) {
		if (encryptedPack == null) {
			encryptedPack = new EncryptedResourcePack();
		}

		ResourcePackProfile.PackFactory factory = new ResourcePackProfile.PackFactory() {
			@Override
			public ResourcePack open(ResourcePackInfo info) {
				return encryptedPack;
			}

			@Override
			public ResourcePack openWithOverlays(ResourcePackInfo info, ResourcePackProfile.Metadata metadata) {
				return encryptedPack;
			}
		};

		ResourcePackProfile profile = ResourcePackProfile.create(
				encryptedPack.getInfo(),
				factory,
				ResourceType.CLIENT_RESOURCES,
				new ResourcePackPosition(true, ResourcePackProfile.InsertionPosition.TOP, false));

		consumer.accept(profile);
	}
}
