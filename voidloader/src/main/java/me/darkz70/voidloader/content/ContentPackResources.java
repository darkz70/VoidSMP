package me.darkz70.voidloader.content;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.FileUtil;

/**
 * A vanilla {@link PackResources} backed only by byte arrays in client memory.
 * No downloaded file is written to disk, so there is no content pack left in
 * resourcepacks/ or in a cache directory after the session ends.
 */
public final class ContentPackResources implements PackResources {

    private final PackLocationInfo location;
    private final Map<String, byte[]> files;
    private final String prefix;
    private final Map<PackType, Set<String>> namespaces;

    public ContentPackResources(PackLocationInfo location, ContentPackData data) {
        this(location, data, "");
    }

    /** Creates a view of the primary pack or of one overlay inside the same data. */
    public ContentPackResources(PackLocationInfo location, ContentPackData data, String prefix) {
        this.location = location;
        this.files = data.files();
        this.prefix = prefix.isEmpty() || prefix.endsWith("/") ? prefix : prefix + "/";
        this.namespaces = scanNamespaces(this.files, this.prefix);
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... pathSegments) {
        FileUtil.validatePath(pathSegments);
        return supplier(files.get(prefix + String.join("/", pathSegments)));
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        String path = type.getDirectory() + "/" + id.getNamespace() + "/" + id.getPath();
        return supplier(files.get(prefix + path));
    }

    @Override
    public void listResources(PackType type, String namespace, String path, PackResources.ResourceOutput visitor) {
        String namespaceRoot = prefix + type.getDirectory() + "/" + namespace + "/";
        String requestedRoot = namespaceRoot + (path.isEmpty() || path.endsWith("/") ? path : path + "/");

        for (Map.Entry<String, byte[]> entry : files.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith(requestedRoot)) {
                continue;
            }
            String resourcePath = key.substring(namespaceRoot.length());
            Identifier identifier = Identifier.tryBuild(namespace, resourcePath);
            if (identifier != null) {
                visitor.accept(identifier, supplier(entry.getValue()));
            }
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return namespaces.getOrDefault(type, Collections.emptySet());
    }

    @Override
    public <T> T getMetadataSection(MetadataSectionType<T> metaReader) throws IOException {
        byte[] metadataBytes = files.get(prefix + PackResources.PACK_META);
        if (metadataBytes == null) {
            return null;
        }
        try (InputStream in = new ByteArrayInputStream(metadataBytes)) {
            ResourceMetadata metadata = ResourceMetadata.fromJsonStream(in);
            return metadata.getSection(metaReader).orElse(null);
        }
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public String packId() {
        return location.id();
    }

    @Override
    public void close() {
        // Byte arrays need no explicit resource cleanup.
    }

    private static IoSupplier<InputStream> supplier(byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        return () -> new ByteArrayInputStream(bytes);
    }

    private static Map<PackType, Set<String>> scanNamespaces(Map<String, byte[]> files, String prefix) {
        Map<PackType, Set<String>> result = new EnumMap<>(PackType.class);
        for (PackType type : PackType.values()) {
            Set<String> namespaces = new HashSet<>();
            String typePrefix = prefix + type.getDirectory() + "/";
            for (String key : files.keySet()) {
                if (!key.startsWith(typePrefix)) {
                    continue;
                }
                String remainder = key.substring(typePrefix.length());
                int slash = remainder.indexOf('/');
                if (slash > 0) {
                    namespaces.add(remainder.substring(0, slash));
                }
            }
            result.put(type, Collections.unmodifiableSet(namespaces));
        }
        return result;
    }
}
