package com.twinspace.service;

import com.twinspace.exception.FaceServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;

@Component
public class PrivatePhotoStorageService {
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final byte[] ASSOCIATED_DATA =
        "TwinSpace:face-photo:v1".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    private final Path storageRoot;
    private final SecretKeySpec encryptionKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public PrivatePhotoStorageService(
        @Value("${app.face.photo-storage-path:private-photos}") String storagePath,
        @Value("${app.face.photo-encryption-key:}") String encodedKey
    ) {
        this.storageRoot = Path.of(storagePath).toAbsolutePath().normalize();
        if (encodedKey == null || encodedKey.isBlank()) {
            this.encryptionKey = null;
            return;
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                "FACE_PHOTO_ENCRYPTION_KEY must be a Base64-encoded 32-byte AES key.");
        }
        if (keyBytes.length != 32) {
            Arrays.fill(keyBytes, (byte) 0);
            throw new IllegalStateException(
                "FACE_PHOTO_ENCRYPTION_KEY must be a Base64-encoded 32-byte AES key.");
        }
        this.encryptionKey = new SecretKeySpec(keyBytes, "AES");
        Arrays.fill(keyBytes, (byte) 0);
    }

    public String store(byte[] photo) {
        requireKey();
        if (photo == null || photo.length == 0) {
            throw new IllegalArgumentException("A photo is required.");
        }
        String storageKey = UUID.randomUUID() + ".enc";
        byte[] nonce = new byte[NONCE_LENGTH];
        secureRandom.nextBytes(nonce);
        byte[] encrypted = null;
        Path target = storagePath(storageKey);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(ASSOCIATED_DATA);
            byte[] ciphertext = cipher.doFinal(photo);
            encrypted = new byte[nonce.length + ciphertext.length];
            System.arraycopy(nonce, 0, encrypted, 0, nonce.length);
            System.arraycopy(ciphertext, 0, encrypted, nonce.length, ciphertext.length);
            Arrays.fill(ciphertext, (byte) 0);

            Files.createDirectories(storageRoot);
            Files.write(target, encrypted,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return storageKey;
        } catch (GeneralSecurityException | IOException exception) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw new FaceServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to save the encrypted face photo.", exception);
        } finally {
            Arrays.fill(nonce, (byte) 0);
            if (encrypted != null) {
                Arrays.fill(encrypted, (byte) 0);
            }
        }
    }

    public byte[] read(String storageKey) {
        requireKey();
        byte[] encrypted;
        try {
            encrypted = Files.readAllBytes(storagePath(storageKey));
        } catch (IOException exception) {
            throw new FaceServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to read the saved face photo.", exception);
        }
        if (encrypted.length <= NONCE_LENGTH) {
            Arrays.fill(encrypted, (byte) 0);
            throw new FaceServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
                "The saved face photo is invalid.");
        }

        byte[] nonce = Arrays.copyOfRange(encrypted, 0, NONCE_LENGTH);
        byte[] ciphertext = Arrays.copyOfRange(encrypted, NONCE_LENGTH, encrypted.length);
        Arrays.fill(encrypted, (byte) 0);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(ASSOCIATED_DATA);
            return cipher.doFinal(ciphertext);
        } catch (GeneralSecurityException exception) {
            throw new FaceServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to decrypt the saved face photo.", exception);
        } finally {
            Arrays.fill(nonce, (byte) 0);
            Arrays.fill(ciphertext, (byte) 0);
        }
    }

    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(storagePath(storageKey));
        } catch (IOException exception) {
            throw new FaceServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to delete the saved face photo.", exception);
        }
    }

    public boolean owns(String storageKey) {
        return storageKey != null && storageKey.matches(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.enc");
    }

    private Path storagePath(String storageKey) {
        if (!owns(storageKey)) {
            throw new IllegalArgumentException("Invalid private photo storage key.");
        }
        Path path = storageRoot.resolve(storageKey).normalize();
        if (!path.getParent().equals(storageRoot)) {
            throw new IllegalArgumentException("Invalid private photo storage key.");
        }
        return path;
    }

    private void requireKey() {
        if (encryptionKey == null) {
            throw new FaceServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                "Encrypted face-photo storage is not configured.");
        }
    }
}
