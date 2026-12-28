package me.darkz70.voidloader.content;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.FileUtil;
import org.jetbrains.annotations.Nullable;

/**
 * Читает ресурсы контент-пака прямо из распакованной папки в кэше VoidLoader.
 * Это обычный {@link PackResources}, но без привязки к мод-контейнеру — папка
 * появляется только на время сеанса на разрешённом сервере.
 */
public final class ContentPackResources implements PackResources {

    private final PackLocationInfo location;
    private final Path root;
    private final Map<PackType, Set<String>> namespaces;

    public ContentPackResources(PackLocationInfo location, Path root) {
        this.location = location;
        this.root = root.toAbsolutePath().normalize();
        this.namespaces = scanNamespaces(this.root);
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... pathSegments) {
        FileUtil.validatePath(pathSegments);
        Path path = resolve(String.join("/", pathSegments));
        return path == null ? null : IoSupplier.create(path);
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        Path path = resolve(type.getDirectory() + "/" + id.getNamespace() + "/" + id.getPath());
        return path == null ? null : IoSupplier.create(path);
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput visitor) {
        if (!namespaces.getOrDefault(type, Collections.emptySet()).contains(namespace)) {
            return;
        }
        Path dir = root.resolve(type.getDirectory()).resolve(namespace).resolve(path).normalize();
        if (!dir.startsWith(root) || !Files.isDirectory(dir)) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.filter(Files::isRegularFile).forEach(file -> {
                String filename = dir.relativize(file).toString().replace(root.getFileSystem().getSeparator(), "/");
                Identifier identifier = Identifier.tryBuild(namespace, filename);
                if (identifier != null) {
                    visitor.accept(identifier, IoSupplier.create(file));
                }
            });
        } catch (IOException e) {
            // Тихо пропускаем — пак всё равно уже частично применён.
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return namespaces.getOrDefault(type, Collections.emptySet());
    }

    @Override
    public <T> T getMetadataSection(MetadataSectionType<T> metaReader) throws IOException {
        Path metaFile = root.resolve("pack.mcmeta");
        if (!Files.isRegularFile(metaFile)) {
            return null;
        }
        try (InputStream in = Files.newInputStream(metaFile)) {
            ResourceMetadata metadata = ResourceMetadata.fromJsonStream(in);
            Optional<T> section = metadata.getSection(metaReader);
            return section.orElse(null);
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
        // Ничего не делаем: папку кэша чистит SessionManager при выходе.
    }

    /** Путь внутри пака или null, если он выходит за пределы папки (защита от path traversal). */
    private @Nullable Path resolve(String relative) {
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root) || !Files.isRegularFile(path)) {
            return null;
        }
        return path;
    }

    private static Map<PackType, Set<String>> scanNamespaces(Path root) {
        Map<PackType, Set<String>> result = new EnumMap<>(PackType.class);
        for (PackType type : PackType.values()) {
            Set<String> namespaces = new HashSet<>();
            Path dir = root.resolve(type.getDirectory());
            if (Files.isDirectory(dir)) {
                try (var stream = Files.list(dir)) {
                    stream.filter(Files::isDirectory).forEach(p -> namespaces.add(p.getFileName().toString()));
                } catch (IOException e) {
                    // Тихо пропускаем — пак с некорректной структурой просто не даст этих ресурсов.
                }
            }
            result.put(type, namespaces);
        }
        return result;
    }
}
