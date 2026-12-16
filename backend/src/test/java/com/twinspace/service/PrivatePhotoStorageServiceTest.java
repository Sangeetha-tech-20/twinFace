package com.twinspace.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PrivatePhotoStorageServiceTest {
    @TempDir
    Path storageDirectory;

    @Test
    void storesEncryptedPhotoAndReadsItBackUntilDeleted() throws Exception {
        PrivatePhotoStorageService storage = new PrivatePhotoStorageService(
            storageDirectory.toString(),
            Base64.getEncoder().encodeToString(new byte[32]));
        byte[] photo = new byte[] { 10, 20, 30, 40, 50 };

        String key = storage.store(photo);
        Path encryptedFile = storageDirectory.resolve(key);

        assertFalse(java.util.Arrays.equals(photo, Files.readAllBytes(encryptedFile)));
        assertArrayEquals(photo, storage.read(key));

        storage.delete(key);
        assertFalse(Files.exists(encryptedFile));
    }
}
