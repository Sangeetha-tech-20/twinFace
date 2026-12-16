ALTER TABLE face_embeddings
    ADD COLUMN encrypted_vector BLOB NULL AFTER vector_hash;

UPDATE face_embeddings
SET active = FALSE,
    deleted_at = COALESCE(deleted_at, CURRENT_TIMESTAMP),
    vector_hash = 'DELETED',
    private_storage_key = 'deleted'
WHERE encrypted_vector IS NULL;

CREATE INDEX idx_face_embeddings_active ON face_embeddings (active);

ALTER TABLE face_embeddings
    ADD CONSTRAINT chk_face_embedding_active_has_vector
    CHECK (active = FALSE OR encrypted_vector IS NOT NULL);
