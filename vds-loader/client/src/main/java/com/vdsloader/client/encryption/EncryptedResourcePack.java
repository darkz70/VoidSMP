package com.vdsloader.client.encryption;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.metadata.PackResourceMetadata;
import net.minecraft.resource.metadata.ResourceMetadataMap;
import net.minecraft.resource.metadata.ResourceMetadataReader;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Кастомный {@link ResourcePack}, который отдаёт зашифрованный контент VDSLoader,
 * расшифровывая его «на лету» в момент запроса ресурса.
 *
 * <p>Это <b>не ресурс-пак, который доставляется игрокам</b> и не {@code registerBuiltinResourcePack}.
 * Это внутренняя расшифровка самого клиентского мода: зашифрованные файлы лежат внутри
 * клиентского JAR (в каталоге {@code encrypted/}), и когда игра запрашивает ресурс
 * {@code vdsloader:...}, этот пак расшифрует соответствующий файл и отдаст готовые bytes.
 * Открыв JAR, игрок видит только шифртекст — не текстуры и не модели.
 */
public class EncryptedResourcePack implements ResourcePack {
	private static final Logger LOGGER = LoggerFactory.getLogger(EncryptedResourcePack.class);

	private static final String NAMESPACE = "vdsloader";
	private static final String PACK_ID = "vdsloader-encrypted";
	private static final int PACK_FORMAT = 34;

	private static final ResourcePackSource SOURCE = new ResourcePackSource() {
		@Override
		public Text decorate(Text packName) {
			return packName;
		}

		@Override
		public boolean canBeEnabledLater() {
			return false;
		}
	};

	private final Map<Identifier, byte[]> encrypted = new HashMap<>();
	private final ResourcePackInfo metadata;

	public EncryptedResourcePack() {
		this.metadata = new ResourcePackInfo(
				PACK_ID,
				Text.literal("VDSLoader — зашифрованный контент"),
				SOURCE,
				Optional.empty());
		load();
	}

	private void load() {
		FabricLoader.getInstance().getModContainer("vdsloader-client").ifPresent(mod -> {
			for (Path root : mod.getRootPaths()) {
				Path dir = root.resolve("encrypted");
				if (!Files.isDirectory(dir)) {
					continue;
				}
				try {
					for (Path file : Files.walk(dir).filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".enc")).toList()) {
						add(dir, file);
					}
				} catch (Exception e) {
					LOGGER.error("VDSLoader: failed to load encrypted resources from {}", dir, e);
				}
			}
		});
		LOGGER.info("VDSLoader: loaded {} encrypted resources", encrypted.size());
	}

	private void add(Path encDir, Path file) throws Exception {
		String rel = encDir.relativize(file).toString().replace('\\', '/');
		// vdsloader/textures/block/loader_block.png.enc
		String noEnc = rel.substring(0, rel.length() - 4);          // снимаем .enc
		int dot = noEnc.lastIndexOf('.');                            // снимаем расширение файла
		String idPath = dot >= 0 ? noEnc.substring(0, dot) : noEnc;  // vdsloader/textures/block/loader_block
		int slash = idPath.indexOf('/');
		if (slash < 0) {
			return;
		}
		String ns = idPath.substring(0, slash);
		String path = idPath.substring(slash + 1);
		if (!NAMESPACE.equals(ns)) {
			return;
		}
		Identifier id = Identifier.of(ns, path);
		encrypted.put(id, Files.readAllBytes(file));
	}

	@Nullable
	@Override
	public InputSupplier<InputStream> open(ResourceType type, Identifier id) {
		byte[] data = encrypted.get(id);
		if (data == null) {
			return null;
		}
		byte[] plain = VDSCrypto.decrypt(data);
		return () -> new ByteArrayInputStream(plain);
	}

	@Nullable
	@Override
	public InputSupplier<InputStream> openRoot(String... segments) {
		return null;
	}

	@Override
	public void findResources(ResourceType type, String namespace, String prefix, ResultConsumer consumer) {
		if (type != ResourceType.CLIENT_RESOURCES || !NAMESPACE.equals(namespace)) {
			return;
		}
		for (Map.Entry<Identifier, byte[]> entry : encrypted.entrySet()) {
			Identifier id = entry.getKey();
			if (id.getPath().startsWith(prefix)) {
				byte[] plain = VDSCrypto.decrypt(entry.getValue());
				consumer.accept(id, () -> new ByteArrayInputStream(plain));
			}
		}
	}

	@Override
	public Set<String> getNamespaces(ResourceType type) {
		return type == ResourceType.CLIENT_RESOURCES ? Set.of(NAMESPACE) : Collections.emptySet();
	}

	@Nullable
	@Override
	public <T> T parseMetadata(ResourceMetadataReader<T> metaReader) {
		PackResourceMetadata pack = new PackResourceMetadata(
				Text.literal("VDSLoader — зашифрованный контент"),
				PACK_FORMAT,
				Optional.empty());
		return ResourceMetadataMap.of(PackResourceMetadata.SERIALIZER, pack).get(metaReader);
	}

	@Override
	public ResourcePackInfo getInfo() {
		return metadata;
	}

	@Override
	public String getId() {
		return PACK_ID;
	}

	@Override
	public void close() {
	}
}
