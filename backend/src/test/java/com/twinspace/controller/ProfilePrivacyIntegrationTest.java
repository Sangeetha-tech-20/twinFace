package com.twinspace.controller;

import com.twinspace.domain.User;
import com.twinspace.domain.FaceEmbedding;
import com.twinspace.domain.UserPhoto;
import com.twinspace.repository.FaceConsentRepository;
import com.twinspace.repository.FaceEmbeddingRepository;
import com.twinspace.repository.UserPhotoRepository;
import com.twinspace.repository.UserRepository;
import com.twinspace.security.JwtService;
import com.twinspace.service.PrivatePhotoStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProfilePrivacyIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private FaceConsentRepository consents;

    @Autowired
    private FaceEmbeddingRepository embeddings;

    @Autowired
    private UserPhotoRepository photos;

    @Autowired
    private PrivatePhotoStorageService photoStorage;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void profileCanBeCreatedUpdatedAndRejectsUnderageBirthDate() throws Exception {
        User user = createUser("profile@example.com");
        String authorization = bearer(user);

        mvc.perform(put("/api/users/{id}/profile", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(profileRequest("2000-01-01", "PRIVATE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dateOfBirth").value("2000-01-01"))
            .andExpect(jsonPath("$.visibility").value("PRIVATE"));

        mvc.perform(put("/api/users/{id}/profile", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(profileRequest("2000-01-01", "ELIGIBLE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.visibility").value("ELIGIBLE"));

        String underageDate = LocalDate.now().minusYears(17).toString();
        mvc.perform(put("/api/users/{id}/profile", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(profileRequest(underageDate, "PRIVATE")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void consentDefaultsToDeniedAndPersistsGrantAndWithdrawalHistory() throws Exception {
        User user = createUser("consent@example.com");
        String authorization = bearer(user);

        mvc.perform(get("/api/users/{id}/face-consent", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.granted").value(false));

        mvc.perform(put("/api/users/{id}/face-consent", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"consentVersion\":\"v2\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.granted").value(true))
            .andExpect(jsonPath("$.grantedAt").isNotEmpty());

        byte[] image = new byte[] { 1, 2, 3, 4, 5 };
        mvc.perform(multipart("/api/users/{id}/face-photo", user.getId())
                .file(new MockMultipartFile("file", "face.png", "image/png", image.clone()))
                .header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.privateStorageKey").doesNotExist());
        UserPhoto storedPhoto = photos.findTopByUserIdAndActiveTrueOrderByCreatedAtDescIdDesc(user.getId())
            .orElseThrow();
        String originalStorageKey = storedPhoto.getPrivateStorageKey();
        org.junit.jupiter.api.Assertions.assertArrayEquals(image,
            photoStorage.read(originalStorageKey));

        mvc.perform(get("/api/users/{id}/face-photo", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isOk())
            .andExpect(result -> org.junit.jupiter.api.Assertions.assertArrayEquals(
                image, result.getResponse().getContentAsByteArray()));

        FaceEmbedding embedding = new FaceEmbedding();
        embedding.setUser(user);
        embedding.setPrivateStorageKey("mysql:test-reference");
        embedding.setModelName("SFace");
        embedding.setModelVersion("2021dec");
        embedding.setVectorHash("test-vector-hash");
        embedding.setEncryptedVector(new byte[] { 1, 2, 3 });
        embeddings.saveAndFlush(embedding);

        mvc.perform(delete("/api/users/{id}/face-consent", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"consentVersion\":\"v2\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.granted").value(false))
            .andExpect(jsonPath("$.withdrawnAt").isNotEmpty());

        org.junit.jupiter.api.Assertions.assertTrue(
            embeddings.findByUserIdAndActiveTrue(user.getId()).isEmpty());
        FaceEmbedding erasedEmbedding = embeddings.findByUserId(user.getId()).orElseThrow();
        assertEquals(false, erasedEmbedding.isActive());
        org.junit.jupiter.api.Assertions.assertNull(erasedEmbedding.getEncryptedVector());
        UserPhoto erasedPhoto = photos.findById(storedPhoto.getId()).orElseThrow();
        assertEquals(false, erasedPhoto.isActive());
        assertEquals("deleted", erasedPhoto.getPrivateStorageKey());
        org.junit.jupiter.api.Assertions.assertFalse(
            java.nio.file.Files.exists(java.nio.file.Path.of("target/test-private-photos")
                .resolve(originalStorageKey)));

        mvc.perform(get("/api/users/{id}/face-consent", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.granted").value(false));

        assertEquals(2, consents.findAll().stream()
            .filter(consent -> consent.getUser().getId().equals(user.getId()))
            .count());
    }

    @Test
    void deletingFacePhotoRemovesItsEncryptedFile() throws Exception {
        User user = createUser("delete-face-photo@example.com");
        String authorization = bearer(user);
        mvc.perform(put("/api/users/{id}/face-consent", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"consentVersion\":\"v2\"}"))
            .andExpect(status().isOk());

        mvc.perform(multipart("/api/users/{id}/face-photo", user.getId())
                .file(new MockMultipartFile("file", "face.png", "image/png", new byte[] { 6, 7, 8 }))
                .header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isCreated());
        UserPhoto storedPhoto = photos.findTopByUserIdAndActiveTrueOrderByCreatedAtDescIdDesc(user.getId())
            .orElseThrow();
        String storageKey = storedPhoto.getPrivateStorageKey();

        mvc.perform(delete("/api/users/{id}/face-photo/{photoId}", user.getId(), storedPhoto.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isNoContent());

        assertEquals(false, photos.findById(storedPhoto.getId()).orElseThrow().isActive());
        org.junit.jupiter.api.Assertions.assertThrows(
            com.twinspace.exception.FaceServiceException.class, () -> photoStorage.read(storageKey));
    }

    @Test
    void photoMetadataResponseNeverExposesPrivateStorageKey() throws Exception {
        User user = createUser("photo@example.com");
        String privateKey = "private-storage-key";

        mvc.perform(post("/api/users/{id}/photos", user.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"privateStorageKey":"private-storage-key","contentType":"image/png","fileSize":123}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.privateStorageKey").doesNotExist())
            .andExpect(result -> org.junit.jupiter.api.Assertions.assertFalse(
                result.getResponse().getContentAsString().contains(privateKey)));
    }

    @Test
    void faceUploadRequiresStoredConsentBeforeCallingTheProcessingService() throws Exception {
        User user = createUser("face-consent-gate@example.com");

        mvc.perform(multipart("/api/users/{id}/face-matches", user.getId())
                .file("file", new byte[] { 1, 2, 3 })
                .header(HttpHeaders.AUTHORIZATION, bearer(user)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message")
                .value("Face matching consent is required before processing an image."));
    }

    private User createUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("test-password"));
        user.setDisplayName("Test User");
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }

    private String profileRequest(String dateOfBirth, String visibility) {
        return """
            {"dateOfBirth":"%s","bio":"Bio","hobbies":"Reading","interests":"Art","visibility":"%s"}
            """.formatted(dateOfBirth, visibility);
    }
}
