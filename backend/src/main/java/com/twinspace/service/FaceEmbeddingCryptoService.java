package com.twinspace.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;

@Component
public class FaceEmbeddingCryptoService {
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final int MAX_VECTOR_DIMENSIONS = 512;
    private static final byte[] ASSOCIATED_DATA =
        "TwinSpace:face-embedding:v1".getBytes(StandardCharsets.UTF_8);

    private final SecretKeySpec key;
    private final SecureRandom secureRandom = new SecureRandom();

    public FaceEmbeddingCryptoService(
        @Value("${app.face.embedding-encryption-key:}") String encodedKey
    ) {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                "FACE_EMBEDDING_ENCRYPTION_KEY must be a Base64-encoded 32-byte AES key.");
        }
        if (keyBytes.length != 32) {
            Arrays.fill(keyBytes, (byte) 0);
            throw new IllegalStateException(
                "FACE_EMBEDDING_ENCRYPTION_KEY must be a Base64-encoded 32-byte AES key.");
        }
        this.key = new SecretKeySpec(keyBytes, "AES");
        Arrays.fill(keyBytes, (byte) 0);
    }

    public byte[] encrypt(float[] vector) {
        byte[] plaintext = serialize(vector);
        byte[] nonce = new byte[NONCE_LENGTH];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(ASSOCIATED_DATA);
            byte[] ciphertext = cipher.doFinal(plaintext);
            return ByteBuffer.allocate(nonce.length + ciphertext.length)
                .put(nonce)
                .put(ciphertext)
                .array();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to encrypt face embedding.", exception);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    public float[] decrypt(byte[] encryptedVector) {
        if (encryptedVector == null || encryptedVector.length < NONCE_LENGTH + 16) {
            throw new IllegalStateException("Stored face embedding is invalid.");
        }
        byte[] nonce = Arrays.copyOfRange(encryptedVector, 0, NONCE_LENGTH);
        byte[] ciphertext = Arrays.copyOfRange(
            encryptedVector, NONCE_LENGTH, encryptedVector.length);
        byte[] plaintext = null;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(ASSOCIATED_DATA);
            plaintext = cipher.doFinal(ciphertext);
            if (plaintext.length == 0 || plaintext.length % Float.BYTES != 0
                || plaintext.length / Float.BYTES > MAX_VECTOR_DIMENSIONS) {
                throw new IllegalStateException("Stored face embedding has an invalid dimension.");
            }
            ByteBuffer buffer = ByteBuffer.wrap(plaintext).order(ByteOrder.BIG_ENDIAN);
            float[] vector = new float[plaintext.length / Float.BYTES];
            for (int index = 0; index < vector.length; index++) {
                vector[index] = buffer.getFloat();
                if (!Float.isFinite(vector[index])) {
                    throw new IllegalStateException("Stored face embedding contains invalid values.");
                }
            }
            return vector;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to decrypt stored face embedding.", exception);
        } finally {
            if (plaintext != null) {
                Arrays.fill(plaintext, (byte) 0);
            }
            Arrays.fill(ciphertext, (byte) 0);
        }
    }

    public String hash(float[] vector) {
        try {
            byte[] bytes = serialize(vector);
            try {
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            } finally {
                Arrays.fill(bytes, (byte) 0);
            }
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to hash face embedding.", exception);
        }
    }

    private byte[] serialize(float[] vector) {
        if (vector == null || vector.length == 0 || vector.length > MAX_VECTOR_DIMENSIONS) {
            throw new IllegalArgumentException("Face embedding has an invalid dimension.");
        }
        ByteBuffer buffer = ByteBuffer.allocate(vector.length * Float.BYTES).order(ByteOrder.BIG_ENDIAN);
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("Face embedding contains invalid values.");
            }
            buffer.putFloat(value);
        }
        return buffer.array();
    }
}
