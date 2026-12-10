ALTER TABLE work_revision ADD COLUMN text_checked_at DATETIME(6);

CREATE TABLE text_review_audit (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT NOT NULL,
    work_id BIGINT,
    scope VARCHAR(24) NOT NULL,
    decision VARCHAR(16) NOT NULL,
    category VARCHAR(24) NOT NULL,
    rule_id BIGINT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY ix_text_review_created (created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
