ALTER TABLE work_revision ADD COLUMN text_checked_at TIMESTAMP(6);

CREATE TABLE work_submission (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_id BIGINT NOT NULL,
    revision_id BIGINT NOT NULL,
    submission_no NUMERIC(20,0) NOT NULL,
    publication_generation NUMERIC(20,0) NOT NULL,
    submission_type VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at TIMESTAMP(6),
    UNIQUE (work_id, submission_no),
    UNIQUE (work_id, id),
    FOREIGN KEY (work_id, revision_id) REFERENCES work_revision (work_id, id)
);

ALTER TABLE work ADD FOREIGN KEY (id, latest_submission_id) REFERENCES work_submission (work_id, id);
ALTER TABLE work ADD FOREIGN KEY (id, public_submission_id) REFERENCES work_submission (work_id, id);

CREATE TABLE work_like (
    work_id BIGINT NOT NULL REFERENCES work(id),
    account_id BIGINT NOT NULL REFERENCES account(id),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (work_id, account_id)
);

CREATE TABLE comment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_id BIGINT NOT NULL REFERENCES work(id),
    author_id BIGINT NOT NULL REFERENCES account(id),
    publication_generation NUMERIC(20,0) NOT NULL,
    body CLOB NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at TIMESTAMP(6),
    deleted_at TIMESTAMP(6)
);

CREATE INDEX ix_comment_visible ON comment(work_id, status, deleted_at, created_at, id);
CREATE INDEX ix_work_square ON work(is_visible, published_at, id);

CREATE TABLE banned_word (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    word VARCHAR(255) NOT NULL,
    normalized_word VARCHAR(255) NOT NULL UNIQUE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE TABLE text_review_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT NOT NULL,
    work_id BIGINT,
    scope VARCHAR(24) NOT NULL,
    decision VARCHAR(16) NOT NULL,
    category VARCHAR(24) NOT NULL,
    rule_id BIGINT,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX ix_text_review_created ON text_review_audit(created_at, id);
