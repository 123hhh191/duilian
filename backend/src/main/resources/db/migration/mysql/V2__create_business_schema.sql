-- Extend the public V1 account table before creating tables that reference it.
ALTER TABLE account
    ENGINE=InnoDB,
    CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci,
    MODIFY COLUMN login_name VARCHAR(100) NOT NULL,
    MODIFY COLUMN role ENUM('USER', 'ADMIN') NOT NULL DEFAULT 'USER',
    MODIFY COLUMN status ENUM('ACTIVE', 'BANNED') NOT NULL DEFAULT 'ACTIVE',
    MODIFY COLUMN created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    ADD COLUMN updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    RENAME INDEX uk_account_login_name TO uq_account_login,
    ADD KEY ix_account_role_created (role, created_at, id);

CREATE TABLE SPRING_SESSION (
    PRIMARY_ID CHAR(36) NOT NULL,
    SESSION_ID CHAR(36) NOT NULL,
    CREATION_TIME BIGINT NOT NULL,
    LAST_ACCESS_TIME BIGINT NOT NULL,
    MAX_INACTIVE_INTERVAL INT NOT NULL,
    EXPIRY_TIME BIGINT NOT NULL,
    PRINCIPAL_NAME VARCHAR(100),
    PRIMARY KEY (PRIMARY_ID),
    UNIQUE KEY SPRING_SESSION_IX1 (SESSION_ID),
    KEY SPRING_SESSION_IX2 (EXPIRY_TIME),
    KEY SPRING_SESSION_IX3 (PRINCIPAL_NAME)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE SPRING_SESSION_ATTRIBUTES (
    SESSION_PRIMARY_ID CHAR(36) NOT NULL,
    ATTRIBUTE_NAME VARCHAR(200) NOT NULL,
    ATTRIBUTE_BYTES BLOB NOT NULL,
    PRIMARY KEY (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
    CONSTRAINT fk_session_attribute_session FOREIGN KEY (SESSION_PRIMARY_ID)
        REFERENCES SPRING_SESSION (PRIMARY_ID) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE zodiac_template (
    id BIGINT NOT NULL AUTO_INCREMENT,
    zodiac_code ENUM('RAT', 'OX', 'TIGER', 'RABBIT', 'DRAGON', 'SNAKE',
        'HORSE', 'GOAT', 'MONKEY', 'ROOSTER', 'DOG', 'PIG') NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    current_version_id BIGINT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_template_zodiac (zodiac_code),
    CONSTRAINT ck_template_enabled CHECK (enabled = FALSE OR current_version_id IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE template_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    template_id BIGINT NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    asset_key VARCHAR(512) NOT NULL,
    asset_sha256 BINARY(32) NOT NULL,
    canvas_width INT UNSIGNED NOT NULL,
    canvas_height INT UNSIGNED NOT NULL,
    layout_version VARCHAR(64) NOT NULL,
    layout_json JSON NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_template_version_no (template_id, version_no),
    UNIQUE KEY uq_template_version_owner (template_id, id),
    CONSTRAINT fk_template_version_template FOREIGN KEY (template_id) REFERENCES zodiac_template (id),
    CONSTRAINT ck_template_dimensions CHECK (canvas_width > 0 AND canvas_height > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE zodiac_template ADD CONSTRAINT fk_template_current_version
    FOREIGN KEY (id, current_version_id) REFERENCES template_version (template_id, id);

CREATE TABLE model_config (
    id BIGINT NOT NULL AUTO_INCREMENT,
    config_key VARCHAR(100) NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    provider VARCHAR(100) NOT NULL,
    model_name VARCHAR(150) NOT NULL,
    endpoint VARCHAR(512) NOT NULL,
    settings_json JSON,
    credential_ref VARCHAR(255),
    credential_ciphertext VARBINARY(4096),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_model_config_version (config_key, version_no),
    CONSTRAINT ck_model_credential CHECK (credential_ref IS NULL OR credential_ciphertext IS NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE active_model (
    id TINYINT NOT NULL DEFAULT 1,
    model_config_id BIGINT NOT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT ck_active_model_singleton CHECK (id = 1),
    CONSTRAINT fk_active_model_config FOREIGN KEY (model_config_id) REFERENCES model_config (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE work (
    id BIGINT NOT NULL AUTO_INCREMENT,
    author_id BIGINT NOT NULL,
    draft_revision_id BIGINT,
    latest_submission_id BIGINT,
    public_submission_id BIGINT,
    publish_requested BOOLEAN NOT NULL DEFAULT FALSE,
    publication_restricted BOOLEAN NOT NULL DEFAULT FALSE,
    publication_generation BIGINT UNSIGNED NOT NULL DEFAULT 0,
    published_at DATETIME(6),
    is_visible TINYINT GENERATED ALWAYS AS (public_submission_id IS NOT NULL) STORED,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_work_author_updated (author_id, updated_at, id),
    KEY ix_work_square (is_visible, published_at, id),
    CONSTRAINT fk_work_author FOREIGN KEY (author_id) REFERENCES account (id),
    CONSTRAINT ck_work_publication CHECK (
        (public_submission_id IS NULL AND published_at IS NULL)
        OR (public_submission_id IS NOT NULL AND published_at IS NOT NULL
            AND publish_requested = TRUE AND publication_restricted = FALSE)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE work_revision (
    id BIGINT NOT NULL AUTO_INCREMENT,
    work_id BIGINT NOT NULL,
    revision_no BIGINT UNSIGNED NOT NULL,
    upper_line TEXT NOT NULL,
    lower_line TEXT NOT NULL,
    theme VARCHAR(255),
    rhyme_standard ENUM('PINGSHUI', 'ZHONGHUA_NEW') NOT NULL,
    template_version_id BIGINT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_work_revision_no (work_id, revision_no),
    UNIQUE KEY uq_work_revision_owner (work_id, id),
    CONSTRAINT fk_revision_work FOREIGN KEY (work_id) REFERENCES work (id),
    CONSTRAINT fk_revision_template FOREIGN KEY (template_version_id) REFERENCES template_version (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE work_submission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    work_id BIGINT NOT NULL,
    revision_id BIGINT NOT NULL,
    submission_no BIGINT UNSIGNED NOT NULL,
    publication_generation BIGINT UNSIGNED NOT NULL,
    submission_type ENUM('INITIAL', 'EDIT', 'REPUBLISH') NOT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED', 'FAILED') NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_work_submission_no (work_id, submission_no),
    UNIQUE KEY uq_work_submission_owner (work_id, id),
    CONSTRAINT fk_submission_revision FOREIGN KEY (work_id, revision_id)
        REFERENCES work_revision (work_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE work
    ADD CONSTRAINT fk_work_draft FOREIGN KEY (id, draft_revision_id) REFERENCES work_revision (work_id, id),
    ADD CONSTRAINT fk_work_latest_submission FOREIGN KEY (id, latest_submission_id) REFERENCES work_submission (work_id, id),
    ADD CONSTRAINT fk_work_public_submission FOREIGN KEY (id, public_submission_id) REFERENCES work_submission (work_id, id);

CREATE TABLE work_like (
    work_id BIGINT NOT NULL,
    account_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (work_id, account_id),
    CONSTRAINT fk_like_work FOREIGN KEY (work_id) REFERENCES work (id),
    CONSTRAINT fk_like_account FOREIGN KEY (account_id) REFERENCES account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE comment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    work_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    publication_generation BIGINT UNSIGNED NOT NULL,
    body TEXT NOT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED', 'FAILED') NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at DATETIME(6),
    deleted_at DATETIME(6),
    PRIMARY KEY (id),
    KEY ix_comment_visible (work_id, status, deleted_at, created_at, id),
    CONSTRAINT fk_comment_work FOREIGN KEY (work_id) REFERENCES work (id),
    CONSTRAINT fk_comment_author FOREIGN KEY (author_id) REFERENCES account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE report (
    id BIGINT NOT NULL AUTO_INCREMENT,
    reporter_id BIGINT NOT NULL,
    target_submission_id BIGINT,
    target_comment_id BIGINT,
    target_snapshot JSON NOT NULL,
    reason TEXT NOT NULL,
    status ENUM('PENDING_REVIEW', 'PENDING_MANUAL', 'PENDING_ACTION', 'CLOSED') NOT NULL DEFAULT 'PENDING_REVIEW',
    resolution TEXT,
    closed_by BIGINT,
    closed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_report_submission (reporter_id, target_submission_id),
    UNIQUE KEY uq_report_comment (reporter_id, target_comment_id),
    KEY ix_report_pending (status, created_at, id),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES account (id),
    CONSTRAINT fk_report_submission FOREIGN KEY (target_submission_id) REFERENCES work_submission (id),
    CONSTRAINT fk_report_comment FOREIGN KEY (target_comment_id) REFERENCES comment (id),
    CONSTRAINT fk_report_closer FOREIGN KEY (closed_by) REFERENCES account (id),
    CONSTRAINT ck_report_target CHECK ((target_submission_id IS NULL) <> (target_comment_id IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE creation_task (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    model_config_id BIGINT NOT NULL,
    mode ENUM('KEYWORDS', 'CONTINUE', 'EXPAND', 'ANALYZE') NOT NULL,
    status ENUM('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED') NOT NULL DEFAULT 'PENDING',
    input_json JSON NOT NULL,
    result_json JSON,
    prompt_version VARCHAR(64) NOT NULL,
    rhyme_data_version VARCHAR(64),
    rule_version VARCHAR(64),
    attempt_count INT UNSIGNED NOT NULL DEFAULT 0,
    available_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    lease_until DATETIME(6),
    claim_token BINARY(16),
    error_code VARCHAR(64),
    error_detail TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at DATETIME(6),
    PRIMARY KEY (id),
    KEY ix_creation_account (account_id, created_at, id),
    KEY ix_creation_available (status, available_at, id),
    KEY ix_creation_lease (status, lease_until, id),
    KEY ix_creation_finished (finished_at, id),
    CONSTRAINT fk_creation_account FOREIGN KEY (account_id) REFERENCES account (id),
    CONSTRAINT fk_creation_model FOREIGN KEY (model_config_id) REFERENCES model_config (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE review_task (
    id BIGINT NOT NULL AUTO_INCREMENT,
    submission_id BIGINT,
    comment_id BIGINT,
    report_id BIGINT,
    service_version VARCHAR(64) NOT NULL,
    rule_version VARCHAR(64) NOT NULL,
    policy_snapshot JSON NOT NULL,
    status ENUM('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED') NOT NULL DEFAULT 'PENDING',
    attempt_count INT UNSIGNED NOT NULL DEFAULT 0,
    available_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    lease_until DATETIME(6),
    claim_token BINARY(16),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_review_submission (submission_id),
    UNIQUE KEY uq_review_comment (comment_id),
    UNIQUE KEY uq_review_report (report_id),
    KEY ix_review_available (status, available_at, id),
    KEY ix_review_lease (status, lease_until, id),
    CONSTRAINT fk_review_submission FOREIGN KEY (submission_id) REFERENCES work_submission (id),
    CONSTRAINT fk_review_comment FOREIGN KEY (comment_id) REFERENCES comment (id),
    CONSTRAINT fk_review_report FOREIGN KEY (report_id) REFERENCES report (id),
    CONSTRAINT ck_review_target CHECK (((submission_id IS NOT NULL)
        + (comment_id IS NOT NULL) + (report_id IS NOT NULL)) = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE review_result (
    id BIGINT NOT NULL AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    attempt_no INT UNSIGNED NOT NULL,
    verdict ENUM('APPROVED', 'REJECTED', 'INCONCLUSIVE', 'ERROR') NOT NULL,
    service_version VARCHAR(64) NOT NULL,
    rule_version VARCHAR(64) NOT NULL,
    evidence_json JSON,
    detail TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_review_result_attempt (task_id, attempt_no),
    CONSTRAINT fk_review_result_task FOREIGN KEY (task_id) REFERENCES review_task (id),
    CONSTRAINT ck_review_attempt_no CHECK (attempt_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE banned_word (
    id BIGINT NOT NULL AUTO_INCREMENT,
    word VARCHAR(255) NOT NULL,
    normalized_word VARCHAR(255) COLLATE utf8mb4_0900_bin NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_banned_word_normalized (normalized_word),
    KEY ix_banned_word_enabled (enabled, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE page_view_event (
    event_id BINARY(16) NOT NULL,
    page_key VARCHAR(100) NOT NULL,
    account_id BIGINT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (event_id),
    KEY ix_page_view_created (created_at),
    CONSTRAINT fk_page_view_account FOREIGN KEY (account_id) REFERENCES account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE admin_action_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    operator_id BIGINT NOT NULL,
    action_code VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id BIGINT NOT NULL,
    reason TEXT NOT NULL,
    detail_json JSON,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_admin_action_target (target_type, target_id, created_at, id),
    KEY ix_admin_action_operator (operator_id, created_at, id),
    CONSTRAINT fk_admin_action_operator FOREIGN KEY (operator_id) REFERENCES account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
