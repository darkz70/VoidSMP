package me.darkz70.voidloader.content;

import com.google.gson.Gson;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import me.darkz70.voidloader.VoidLoaderMod;
import me.darkz70.voidloader.config.VoidLoaderConfig;

/**
 * Downloads a manifest and a zip archive into memory, verifies SHA-1, and
 * unpacks the archive without creating any files on the player's disk.
 */
public final class PackDownloader {

    private static final Gson GSON = new Gson();
    private static final int MAX_MANIFEST_BYTES = 1024 * 1024;
    private static final int MAX_ZIP_BYTES = 64 * 1024 * 1024;
    private static final int MAX_UNPACKED_BYTES = 128 * 1024 * 1024;
    private static final int MAX_ENTRIES = 10_000;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    private final String host;

    public PackDownloader(String host) {
        this.host = host;
    }

    private record Manifest(String version, String url, String sha1) {
    }

    /** Downloads and unpacks the pack, returning only an in-memory representation. */
    public ContentPackData downloadContent() throws IOException, InterruptedException {
        VoidLoaderConfig config = VoidLoaderConfig.get();
        if (config.manifestUrl == null || config.manifestUrl.isBlank()) {
            throw new IOException("config/voidloader.json has no manifestUrl");
        }

        Manifest manifest = fetchManifest(config.manifestUrl);
        if (manifest.url == null || manifest.url.isBlank()) {
            throw new IOException("The manifest does not contain a content url");
        }
        String expectedSha1 = normalizeSha1(manifest.sha1);
        byte[] archive = downloadBytes(
                manifest.url,
                Duration.ofMinutes(5),
                MAX_ZIP_BYTES,
                expectedSha1);

        if (VoidLoaderConfig.get().verbose) {
            VoidLoaderMod.LOGGER.info("VoidLoader: downloaded content for \"{}\" (version={})", host, manifest.version);
        }
        return unpack(archive);
    }

    private Manifest fetchManifest(String url) throws IOException, InterruptedException {
        byte[] body = downloadBytes(url, Duration.ofSeconds(60), MAX_MANIFEST_BYTES, null);
        try {
            Manifest manifest = GSON.fromJson(new String(body, StandardCharsets.UTF_8), Manifest.class);
            if (manifest == null) {
                throw new IOException("The manifest is empty");
            }
            return manifest;
        } catch (RuntimeException e) {
            throw new IOException("Cannot parse the content manifest", e);
        }
    }

    /** Reads a response with a hard size limit and optionally verifies its SHA-1. */
    private static byte[] downloadBytes(String url, Duration timeout, int maxBytes, String expectedSha1)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(parseHttpUri(url))
                .timeout(timeout)
                .header("User-Agent", "VoidLoader-ContentFetcher/1.0")
                .GET()
                .build();
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() / 100 != 2) {
                throw new IOException("HTTP " + response.statusCode() + " while downloading " + url);
            }

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            MessageDigest digest = expectedSha1 == null ? null : newSha1();
            byte[] buffer = new byte[8192];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                if (read == 0) {
                    continue;
                }
                total += read;
                if (total > maxBytes) {
                    throw new IOException("Downloaded content exceeds the " + maxBytes + " byte limit");
                }
                if (digest != null) {
                    digest.update(buffer, 0, read);
                }
                output.write(buffer, 0, read);
            }

            if (digest != null) {
                String actualSha1 = hex(digest.digest());
                if (!expectedSha1.equals(actualSha1)) {
                    throw new IOException("SHA-1 mismatch: expected " + expectedSha1 + ", got " + actualSha1);
                }
            }
            return output.toByteArray();
        }
    }

    /** Unpacks a zip into byte arrays with zip-slip, duplicate, and size checks. */
    private static ContentPackData unpack(byte[] archive) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        long totalUnpacked = 0;
        int entries = 0;

        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                if (++entries > MAX_ENTRIES) {
                    throw new IOException("The content archive contains too many entries");
                }
                String name = validateEntryName(entry.getName());
                if (files.containsKey(name)) {
                    throw new IOException("Duplicate content archive entry: " + name);
                }

                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = zip.read(buffer)) != -1) {
                    if (read == 0) {
                        continue;
                    }
                    totalUnpacked += read;
                    if (totalUnpacked > MAX_UNPACKED_BYTES) {
                        throw new IOException("Unpacked content exceeds the size limit");
                    }
                    output.write(buffer, 0, read);
                }
                files.put(name, output.toByteArray());
                zip.closeEntry();
            }
        }

        if (!files.containsKey("pack.mcmeta")) {
            throw new IOException("The content archive has no root pack.mcmeta");
        }
        return new ContentPackData(files);
    }

    private static String validateEntryName(String name) throws IOException {
        if (name == null || name.isEmpty() || name.startsWith("/") || name.indexOf('\\') >= 0
                || name.indexOf('\0') >= 0) {
            throw new IOException("Unsafe content archive entry: " + name);
        }
        String[] segments = name.split("/", -1);
        for (String segment : segments) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw new IOException("Unsafe content archive entry: " + name);
            }
        }
        return name;
    }

    private static URI parseHttpUri(String url) throws IOException {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
                throw new IOException("Only HTTP(S) content URLs are supported");
            }
            return uri;
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid content URL: " + url, e);
        }
    }

    private static String normalizeSha1(String value) throws IOException {
        if (value == null || !value.trim().matches("(?i)[0-9a-f]{40}")) {
            throw new IOException("The manifest must contain a 40-character SHA-1");
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static MessageDigest newSha1() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 is not available", e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(String.format(Locale.ROOT, "%02x", value));
        }
        return result.toString();
    }
}
