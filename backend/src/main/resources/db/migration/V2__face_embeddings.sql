CREATE TABLE face_embeddings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    private_storage_key VARCHAR(500) NOT NULL,
    model_name VARCHAR(100) NOT NULL,
    model_version VARCHAR(50) NOT NULL,
    vector_hash VARCHAR(128) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_face_embedding_user UNIQUE (user_id),
    CONSTRAINT fk_face_embedding_user FOREIGN KEY (user_id) REFERENCES users(id)
);
