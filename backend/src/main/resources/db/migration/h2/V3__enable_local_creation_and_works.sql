CREATE TABLE model_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key VARCHAR(100) NOT NULL,
    version_no INT NOT NULL,
    provider VARCHAR(100) NOT NULL,
    model_name VARCHAR(150) NOT NULL,
    endpoint VARCHAR(512) NOT NULL,
    settings_json CLOB,
    credential_ref VARCHAR(255),
    credential_ciphertext VARBINARY(4096),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (config_key, version_no)
);

CREATE TABLE active_model (
    id TINYINT PRIMARY KEY CHECK (id = 1),
    model_config_id BIGINT NOT NULL REFERENCES model_config(id),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE work (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    author_id BIGINT NOT NULL REFERENCES account(id),
    draft_revision_id BIGINT,
    latest_submission_id BIGINT,
    public_submission_id BIGINT,
    publish_requested BOOLEAN NOT NULL DEFAULT FALSE,
    publication_restricted BOOLEAN NOT NULL DEFAULT FALSE,
    publication_generation NUMERIC(20,0) NOT NULL DEFAULT 0,
    published_at TIMESTAMP(6),
    is_visible BOOLEAN GENERATED ALWAYS AS (public_submission_id IS NOT NULL),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE work_revision (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_id BIGINT NOT NULL REFERENCES work(id),
    revision_no NUMERIC(20,0) NOT NULL,
    upper_line CLOB NOT NULL,
    lower_line CLOB NOT NULL,
    theme VARCHAR(255),
    rhyme_standard VARCHAR(24) NOT NULL,
    template_version_id BIGINT,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    title VARCHAR(20),
    description VARCHAR(300),
    UNIQUE (work_id, id),
    UNIQUE (work_id, revision_no)
);

ALTER TABLE work ADD CONSTRAINT fk_local_work_draft
    FOREIGN KEY (id, draft_revision_id) REFERENCES work_revision (work_id, id);

CREATE TABLE creation_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL REFERENCES account(id),
    model_config_id BIGINT NOT NULL REFERENCES model_config(id),
    mode VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    input_json CLOB NOT NULL,
    result_json CLOB,
    prompt_version VARCHAR(64) NOT NULL,
    rhyme_data_version VARCHAR(64),
    rule_version VARCHAR(64),
    attempt_count INT NOT NULL DEFAULT 0,
    available_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lease_until TIMESTAMP(6),
    claim_token BINARY(16),
    error_code VARCHAR(64),
    error_detail CLOB,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMP(6)
);
