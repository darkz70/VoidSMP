package me.darkz70.voidloader.content;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import me.darkz70.voidloader.VoidLoaderMod;
import me.darkz70.voidloader.config.VoidLoaderConfig;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Скачивает контент-пак с сервера: читает JSON-манифест, при необходимости
 * качает zip, сверяет SHA-1 и распаковывает во временный кэш клиента.
 * <p>
 * Это именно «доставка по сети»: у игрока нет ни модов, ни файлов с кодом —
 * только временные ресурсы (текстуры/модели/звуки) в кэше VoidLoader.
 */
public final class PackDownloader {

    private static final Logger LOGGER = LogManager.getLogger("VoidLoader");

    private static final Gson GSON = new Gson();

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(java.time.Duration.ofSeconds(20))
            .build();

    private final String host;

    public PackDownloader(String host) {
        this.host = host;
    }

    /** Манифест контент-пака. */
    private record Manifest(String version, String url, String sha1) {
    }

    /**
     * Загружает и распаковывает контент, возвращая путь к корневой папке пака
     * (там лежат {@code pack.mcmeta} и {@code assets/}).
     */
    public Path downloadContent() throws IOException, InterruptedException {
        VoidLoaderConfig config = VoidLoaderConfig.get();
        if (config.manifestUrl == null || config.manifestUrl.isBlank()) {
            throw new IOException("В config/voidloader.json не задан manifestUrl — доставка контента невозможна");
        }

        Manifest manifest = fetchManifest(config.manifestUrl);
        if (manifest.url == null || manifest.url.isBlank()) {
            throw new IOException("Манифест не содержит url контент-пака");
        }
        String expectedSha1 = manifest.sha1 == null ? "" : manifest.sha1.trim().toLowerCase(Locale.ROOT);

        Path cacheDir = cacheDir();
        Files.createDirectories(cacheDir);
        Path zipFile = cacheDir.resolve("content.zip");
        Path contentDir = cacheDir.resolve("content");

        boolean needDownload = expectedSha1.isEmpty()
                || !Files.isRegularFile(zipFile)
                || !expectedSha1.equals(sha1OfFile(zipFile));

        if (needDownload) {
            LOGGER.info("VoidLoader: скачиваю контент-пак для сервера \"{}\" (version={}, url={})",
                    host, manifest.version, manifest.url);
            Path tmpFile = cacheDir.resolve("content.zip.tmp");
            downloadToFile(manifest.url, tmpFile, expectedSha1);
            Files.deleteIfExists(zipFile);
            Files.move(tmpFile, zipFile, StandardCopyOption.REPLACE_EXISTING);
        } else {
            LOGGER.info("VoidLoader: контент-пак уже в кэше и совпадает по SHA-1 — скачивание не требуется");
        }

        unpack(zipFile, contentDir);
        return contentDir;
    }

    private Manifest fetchManifest(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(java.time.Duration.ofSeconds(60))
                .header("User-Agent", "VoidLoader-ContentFetcher/1.0 (+https://github.com/darkz70/VoidSMP)")
                .GET()
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            throw new IOException("Манифест недоступен: HTTP " + response.statusCode() + " для " + url);
        }
        Manifest manifest = GSON.fromJson(response.body(), Manifest.class);
        if (manifest == null) {
            throw new IOException("Манифест пуст или не парсится: " + url);
        }
        return manifest;
    }

    private void downloadToFile(String url, Path target, String expectedSha1)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(java.time.Duration.ofMinutes(5))
                .header("User-Agent", "VoidLoader-ContentFetcher/1.0 (+https://github.com/darkz70/VoidSMP)")
                .GET()
                .build();
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("Контент-пак недоступен: HTTP " + response.statusCode() + " для " + url);
        }
        Files.deleteIfExists(target);
        try (InputStream in = response.body()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        if (!expectedSha1.isEmpty()) {
            String actual = sha1OfFile(target);
            if (!expectedSha1.equals(actual)) {
                Files.deleteIfExists(target);
                throw new IOException("SHA-1 контент-пака не совпал (ожидался " + expectedSha1 + ", получен " + actual + ")");
            }
        }
    }

    /** Распаковывает zip в папку, предварительно её очистив. Защищено от zip-slip. */
    private void unpack(Path zipFile, Path targetDir) throws IOException {
        if (Files.exists(targetDir)) {
            deleteRecursively(targetDir);
        }
        Files.createDirectories(targetDir);
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(zipFile), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                Path out = targetDir.resolve(entry.getName()).normalize();
                if (!out.startsWith(targetDir)) {
                    throw new IOException("Подозрительный путь в архиве: " + entry.getName());
                }
                Files.createDirectories(out.getParent());
                Files.copy(zip, out, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void deleteRecursively(Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        try (var walk = Files.walk(path)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }

    private static String sha1OfFile(Path file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) >= 0) {
                    digest.update(buffer, 0, read);
                }
            }
            StringBuilder sb = new StringBuilder();
            for (byte b : digest.digest()) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static Path cacheDir() {
        return FabricLoader.getInstance().getGameDir().resolve("voidloader").resolve("cache");
    }
}
