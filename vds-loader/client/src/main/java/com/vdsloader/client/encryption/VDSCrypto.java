package com.vdsloader.client.encryption;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Расшифровка контента VDSLoader.
 *
 * <p>Файлы в JAR хранятся зашифрованными (AES-256-GCM). Формат каждого зашифрованного
 * файла: {@code IV (12 байт) || ciphertext || tag (16 байт)}. Ключ формируется как
 * SHA-256 от строки и закреплён в коде клиентского мода. Это не «необходимая
 * криптография» — ключ всегда в коде, поэтому задача шифрования здесь это поднять
 * порог извлечения: открыв JAR, игрок видит не текстуры/модели, а шифртекст.
 */
public final class VDSCrypto {
	private static final int IV_LENGTH = 12;
	private static final int TAG_BITS = 128;

	/** 32 байта, совпадает с ключом, которым файлы шифровал скрипт сборки. */
	public static final byte[] KEY = sha256("VDSLoader-encryption-key");

	private VDSCrypto() {
	}

	private static byte[] sha256(String s) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
		} catch (Exception e) {
			throw new RuntimeException("VDSLoader: SHA-256 unavailable", e);
		}
	}

	/** Расшифровывает данные формата {@code IV || ciphertext || tag}. */
	public static byte[] decrypt(byte[] data) {
		try {
			byte[] iv = Arrays.copyOfRange(data, 0, IV_LENGTH);
			byte[] ct = Arrays.copyOfRange(data, IV_LENGTH, data.length);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(KEY, "AES"), new GCMParameterSpec(TAG_BITS, iv));
			return cipher.doFinal(ct);
		} catch (Exception e) {
			throw new RuntimeException("VDSLoader: failed to decrypt resource", e);
		}
	}
}
