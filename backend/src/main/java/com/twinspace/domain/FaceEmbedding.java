package com.twinspace.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;

import java.sql.Types;
import java.time.Instant;

@Entity
@Table(name = "face_embeddings", indexes = @Index(name = "idx_face_embeddings_active", columnList = "active"))
public class FaceEmbedding extends BaseEntity {
    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "private_storage_key", nullable = false, length = 500)
    private String privateStorageKey;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "model_version", nullable = false, length = 50)
    private String modelVersion;

    @Column(name = "vector_hash", nullable = false, length = 128)
    private String vectorHash;

    @JdbcTypeCode(Types.LONGVARBINARY)
    @Column(name = "encrypted_vector")
    private byte[] encryptedVector;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "deleted_at")
    private Instant deletedAt;

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getPrivateStorageKey() { return privateStorageKey; }
    public void setPrivateStorageKey(String privateStorageKey) { this.privateStorageKey = privateStorageKey; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getVectorHash() { return vectorHash; }
    public void setVectorHash(String vectorHash) { this.vectorHash = vectorHash; }
    public byte[] getEncryptedVector() { return encryptedVector; }
    public void setEncryptedVector(byte[] encryptedVector) { this.encryptedVector = encryptedVector; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
}
