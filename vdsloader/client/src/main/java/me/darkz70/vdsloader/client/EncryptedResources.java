package me.darkz70.vdsloader.client;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import net.minecraft.server.packs.resources.IoSupplier;

/**
 * Decrypts VDSLoader assets while they are read by the client resource manager.
 *
 * <p>The key is deliberately bundled with the client mod, as requested. This is
 * an obstacle to casual extraction, not a security boundary: a user who has the
 * JAR or access to the client process can still recover the decrypted bytes.
 */
public final class EncryptedResources {

    private static final byte[] MAGIC = "VDSENC01".getBytes(StandardCharsets.US_ASCII);
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final int MAX_RESOURCE_BYTES = 256 * 1024 * 1024;
    private static final String KEY_RESOURCE = "/vdsloader/encryption.key";

    private EncryptedResources() {
    }

    /** Wraps a resource supplier without writing decrypted data to disk. */
    public static IoSupplier<InputStream> wrap(IoSupplier<InputStream> supplier) {
        if (supplier == null) {
            return null;
        }
        return () -> {
            try (InputStream input = supplier.get()) {
                return new ByteArrayInputStream(decode(readAll(input)));
            }
        };
    }

    private static byte[] readAll(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(MAX_RESOURCE_BYTES + 1);
        if (bytes.length > MAX_RESOURCE_BYTES) {
            throw new IOException("VDSLoader asset exceeds the 256 MiB safety limit");
        }
        return bytes;
    }

    private static byte[] decode(byte[] bytes) throws IOException {
        if (!hasMagic(bytes)) {
            // Fabric-generated pack metadata and plaintext language files pass
            // through unchanged.
            return bytes;
        }
        return decrypt(bytes);
    }

    private static boolean hasMagic(byte[] bytes) {
        if (bytes.length < MAGIC.length) {
            return false;
        }
        for (int i = 0; i < MAGIC.length; i++) {
            if (bytes[i] != MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    private static byte[] decrypt(byte[] encrypted) throws IOException {
        int headerLength = MAGIC.length + IV_LENGTH;
        if (encrypted.length < headerLength + TAG_LENGTH_BITS / Byte.SIZE) {
            throw new IOException("Truncated VDSLoader encrypted asset");
        }

        byte[] iv = Arrays.copyOfRange(encrypted, MAGIC.length, headerLength);
        byte[] ciphertext = Arrays.copyOfRange(encrypted, headerLength, encrypted.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    new SecretKeySpec(KeyHolder.KEY, "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return cipher.doFinal(ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IOException("Could not decrypt VDSLoader asset", e);
        }
    }

    private static byte[] loadKey() {
        try (InputStream input = EncryptedResources.class.getResourceAsStream(KEY_RESOURCE)) {
            if (input == null) {
                throw new IOException("Missing " + KEY_RESOURCE);
            }
            String hex = new String(input.readAllBytes(), StandardCharsets.US_ASCII).trim();
            byte[] key = HexFormat.of().parseHex(hex);
            if (key.length != 32) {
                throw new IOException("VDSLoader key must contain 32 bytes");
            }
            return key;
        } catch (IOException | RuntimeException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static final class KeyHolder {
        private static final byte[] KEY = loadKey();
    }
}
