CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'DISABLED', 'DELETED'))
);

CREATE TABLE user_profiles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    date_of_birth DATE NOT NULL,
    bio VARCHAR(500),
    hobbies VARCHAR(500),
    interests VARCHAR(500),
    visibility VARCHAR(20) NOT NULL DEFAULT 'PRIVATE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_profiles_user UNIQUE (user_id),
    CONSTRAINT fk_user_profiles_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT ck_profile_visibility CHECK (visibility IN ('PRIVATE', 'FRIENDS', 'ELIGIBLE'))
);

CREATE TABLE user_photos (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    private_storage_key VARCHAR(500) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_user_photos_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE face_consents (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    granted BOOLEAN NOT NULL,
    consent_version VARCHAR(30) NOT NULL,
    granted_at TIMESTAMP NULL,
    withdrawn_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_face_consents_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE INDEX idx_face_consents_user ON face_consents(user_id);

CREATE TABLE personality_questions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_text VARCHAR(500) NOT NULL,
    category VARCHAR(100) NOT NULL,
    weight DECIMAL(5,2) NOT NULL DEFAULT 1.00,
    options_json JSON,
    position INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uk_personality_question_position UNIQUE (position)
);

CREATE TABLE personality_answers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    selected_option VARCHAR(100) NOT NULL,
    score DECIMAL(5,2) NOT NULL,
    answered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_personality_answer UNIQUE (user_id, question_id),
    CONSTRAINT fk_personality_answers_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_personality_answers_question FOREIGN KEY (question_id) REFERENCES personality_questions(id)
);

CREATE TABLE match_results (
    id BIGINT NOT NULL AUTO_INCREMENT,
    requester_id BIGINT NOT NULL,
    matched_user_id BIGINT NOT NULL,
    match_type VARCHAR(20) NOT NULL,
    face_score DECIMAL(5,2),
    character_score DECIMAL(5,2),
    overall_score DECIMAL(5,2) NOT NULL,
    explanation VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_match_requester FOREIGN KEY (requester_id) REFERENCES users(id),
    CONSTRAINT fk_match_matched FOREIGN KEY (matched_user_id) REFERENCES users(id),
    CONSTRAINT ck_match_type CHECK (match_type IN ('FACE', 'CHARACTER', 'DOUBLE')),
    CONSTRAINT ck_match_scores CHECK (
        overall_score >= 0 AND overall_score <= 100
        AND (face_score IS NULL OR (face_score >= 0 AND face_score <= 100))
        AND (character_score IS NULL OR (character_score >= 0 AND character_score <= 100))
    )
);

CREATE INDEX idx_match_requester_created ON match_results(requester_id, created_at);
CREATE INDEX idx_match_matched_created ON match_results(matched_user_id, created_at);

CREATE TABLE saved_matches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    match_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_saved_match UNIQUE (user_id, match_id),
    CONSTRAINT fk_saved_match_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_saved_match_result FOREIGN KEY (match_id) REFERENCES match_results(id)
);

CREATE TABLE user_blocks (
    id BIGINT NOT NULL AUTO_INCREMENT,
    blocker_id BIGINT NOT NULL,
    blocked_id BIGINT NOT NULL,
    reason VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_block UNIQUE (blocker_id, blocked_id),
    CONSTRAINT fk_blocker FOREIGN KEY (blocker_id) REFERENCES users(id),
    CONSTRAINT fk_blocked FOREIGN KEY (blocked_id) REFERENCES users(id)
);

CREATE TABLE user_reports (
    id BIGINT NOT NULL AUTO_INCREMENT,
    reporter_id BIGINT NOT NULL,
    reported_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_reporter FOREIGN KEY (reporter_id) REFERENCES users(id),
    CONSTRAINT fk_reported FOREIGN KEY (reported_id) REFERENCES users(id),
    CONSTRAINT ck_report_status CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED'))
);

CREATE TABLE audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_user_id BIGINT,
    action VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100),
    entity_id BIGINT,
    details VARCHAR(2000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_user_id) REFERENCES users(id)
);

CREATE INDEX idx_audit_action_created ON audit_logs(action, created_at);

INSERT INTO personality_questions (question_text, category, weight, options_json, position, active) VALUES
('Do you prefer spending time with a group or alone?', 'Social', 1.20, '["Strongly group","Mostly group","Balanced","Mostly alone","Strongly alone"]', 1, TRUE),
('How do you usually start a conversation?', 'Communication', 1.00, '["Initiate easily","Sometimes initiate","Wait and respond","Prefer not to initiate"]', 2, TRUE),
('How spontaneous are your daily plans?', 'Lifestyle', 1.10, '["Very spontaneous","Mostly spontaneous","Balanced","Mostly planned","Highly planned"]', 3, TRUE),
('How do you make important decisions?', 'Decision making', 1.30, '["Quickly","With limited reflection","Balanced","With careful analysis","After extensive research"]', 4, TRUE),
('How important is exploring new places?', 'Travel', 1.00, '["Essential","Important","Neutral","Low priority","Not important"]', 5, TRUE),
('How often do you attend social gatherings?', 'Social habits', 1.10, '["Very often","Often","Sometimes","Rarely","Never"]', 6, TRUE),
('Which describes your ideal weekend?', 'Lifestyle', 1.20, '["Active outdoors","Social events","Creative hobby","Quiet rest","Mix of activities"]', 7, TRUE),
('How do you prefer to communicate?', 'Communication', 1.00, '["Face to face","Video call","Voice call","Text messages","Written notes"]', 8, TRUE),
('How much structure do you want in a routine?', 'Daily routine', 1.20, '["Very little","Some flexibility","Balanced","Mostly structured","Fully structured"]', 9, TRUE),
('How often do you try a new hobby?', 'Hobbies', 1.10, '["Very often","Often","Sometimes","Rarely","Never"]', 10, TRUE),
('How important are personal values in choosing friends?', 'Values', 1.40, '["Essential","Very important","Important","Slightly important","Not important"]', 11, TRUE),
('What type of music do you usually prefer?', 'Interests', 0.90, '["Pop","Rock","Classical","Electronic","Varied"]', 12, TRUE),
('How comfortable are you sharing personal opinions?', 'Communication', 1.10, '["Very comfortable","Comfortable","Cautious","Reluctant","Private"]', 13, TRUE),
('How do you recharge after a busy day?', 'Lifestyle', 1.10, '["Social time","Exercise","Creative activity","Quiet time","Rest"]', 14, TRUE),
('How much do you enjoy group projects?', 'Social', 1.20, '["Love them","Enjoy them","Neutral","Prefer working alone","Avoid them"]', 15, TRUE);
