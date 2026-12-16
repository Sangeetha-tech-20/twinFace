package com.twinspace.service;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class FaceEmbeddingCryptoServiceTest {
    private static final String TEST_KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptsAndDecryptsEmbeddingWithoutStoringPlaintext() {
        FaceEmbeddingCryptoService crypto = new FaceEmbeddingCryptoService(TEST_KEY);
        float[] vector = { 0.25f, -0.75f, 0.5f };

        byte[] encrypted = crypto.encrypt(vector);

        assertNotNull(encrypted);
        assertNotEquals(Arrays.toString(vector), Arrays.toString(encrypted));
        assertArrayEquals(vector, crypto.decrypt(encrypted));
    }

    @Test
    void rejectsTamperedCiphertext() {
        FaceEmbeddingCryptoService crypto = new FaceEmbeddingCryptoService(TEST_KEY);
        byte[] encrypted = crypto.encrypt(new float[] { 1.0f, 0.0f });
        encrypted[encrypted.length - 1] ^= 1;

        assertThrows(IllegalStateException.class, () -> crypto.decrypt(encrypted));
    }

    @Test
    void rejectsMissingOrInvalidEncryptionKey() {
        assertThrows(IllegalStateException.class, () -> new FaceEmbeddingCryptoService(""));
        assertThrows(IllegalStateException.class, () -> new FaceEmbeddingCryptoService("not-base64"));
    }
}
