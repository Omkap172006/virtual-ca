package com.virtualca.service.gst;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Application-level AES-256-GCM encryption service for sensitive GST compliance credentials.
 * Format: {keyVersion}:{base64(12-byte-iv)}:{base64(ciphertext+128-bit-tag)}
 */
@Service
public class CredentialEncryptionService {

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final String rawKey;
    private final String activeKeyVersion;
    private final boolean required;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, SecretKey> keyRing = new ConcurrentHashMap<>();

    public CredentialEncryptionService(
            @Value("${app.encryption.key:}") String rawKey,
            @Value("${app.encryption.key-version:v1}") String activeKeyVersion,
            @Value("${app.encryption.required:false}") boolean required) {
        this.rawKey = rawKey;
        this.activeKeyVersion = (activeKeyVersion == null || activeKeyVersion.isBlank()) ? "v1" : activeKeyVersion.trim();
        this.required = required;
    }

    @PostConstruct
    public void init() {
        if (rawKey == null || rawKey.isBlank()) {
            if (required) {
                throw new IllegalStateException("APP_ENCRYPTION_KEY is required when encryption is enabled");
            }
            return;
        }
        SecretKey key = parseAndValidateKey(rawKey);
        keyRing.put(activeKeyVersion, key);
    }

    /**
     * Registers an additional historical key version for key-rotation decryption tests or multi-version setups.
     */
    public void registerKeyVersion(String version, String encodedKey) {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("Key version is required");
        }
        keyRing.put(version.trim(), parseAndValidateKey(encodedKey));
    }

    public boolean isConfigured() {
        return keyRing.containsKey(activeKeyVersion);
    }

    public String getActiveKeyVersion() {
        return activeKeyVersion;
    }

    public String encrypt(String plaintext) {
        if (plaintext == null) {
            return null;
        }
        SecretKey key = keyRing.get(activeKeyVersion);
        if (key == null) {
            throw new IllegalStateException(
                    "Credential encryption key is not configured. Set APP_ENCRYPTION_KEY (32-byte Base64 or 64-char hex).");
        }
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            return activeKeyVersion + ":"
                    + Base64.getEncoder().encodeToString(iv) + ":"
                    + Base64.getEncoder().encodeToString(cipherBytes);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to encrypt credential", ex);
        }
    }

    public String decrypt(String encryptedPayload) {
        if (encryptedPayload == null || encryptedPayload.isBlank()) {
            return null;
        }
        String[] parts = encryptedPayload.split(":", -1);
        if (parts.length != 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) {
            throw new IllegalStateException("Malformed encrypted credential payload");
        }
        String version = parts[0];
        SecretKey key = keyRing.get(version);
        if (key == null) {
            throw new IllegalStateException("Encryption key version '" + version + "' is not available");
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] cipherBytes = Base64.getDecoder().decode(parts[2]);
            if (iv.length != GCM_IV_BYTES) {
                throw new IllegalStateException("Invalid encryption IV length");
            }
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Corrupted encrypted credential encoding", ex);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Credential authentication or decryption failed (possible tampering)", ex);
        }
    }

    public static String maskUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        String trimmed = username.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return trimmed.substring(0, 2) + "****" + trimmed.substring(trimmed.length() - 2);
    }

    private static SecretKey parseAndValidateKey(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalStateException("APP_ENCRYPTION_KEY must not be blank");
        }
        String trimmed = raw.trim();
        byte[] keyBytes;
        if (trimmed.length() == 64 && trimmed.matches("^[0-9a-fA-F]+$")) {
            keyBytes = HexFormat.of().parseHex(trimmed);
        } else {
            try {
                keyBytes = Base64.getDecoder().decode(trimmed);
            } catch (IllegalArgumentException ex) {
                throw new IllegalStateException(
                        "Invalid APP_ENCRYPTION_KEY format: expected 32-byte Base64 or 64-char hex string", ex);
            }
        }
        if (keyBytes.length != KEY_BYTES) {
            throw new IllegalStateException(
                    "Invalid APP_ENCRYPTION_KEY length: expected 32 bytes (256 bits), found " + keyBytes.length + " bytes");
        }
        return new SecretKeySpec(keyBytes, ALGORITHM);
    }
}
