ALTER TABLE text_review_audit ADD COLUMN matched_normalized_word VARCHAR(255);

CREATE TABLE report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reporter_id BIGINT NOT NULL REFERENCES account(id),
    target_submission_id BIGINT REFERENCES work_submission(id),
    target_comment_id BIGINT REFERENCES comment(id),
    target_snapshot CLOB NOT NULL,
    reason VARCHAR(255) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING_REVIEW',
    resolution VARCHAR(255),
    closed_by BIGINT REFERENCES account(id),
    closed_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE (reporter_id, target_submission_id),
    UNIQUE (reporter_id, target_comment_id),
    CHECK ((target_submission_id IS NULL) <> (target_comment_id IS NULL))
);

CREATE TABLE review_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT UNIQUE REFERENCES work_submission(id),
    comment_id BIGINT UNIQUE REFERENCES comment(id),
    report_id BIGINT UNIQUE REFERENCES report(id),
    service_version VARCHAR(64) NOT NULL,
    rule_version VARCHAR(64) NOT NULL,
    policy_snapshot CLOB NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    available_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    lease_until TIMESTAMP(6),
    claim_token BINARY(16),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at TIMESTAMP(6)
);
CREATE INDEX ix_review_available ON review_task(status, available_at, id);
CREATE TABLE review_result (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL REFERENCES review_task(id),
    attempt_no INT NOT NULL,
    verdict VARCHAR(16) NOT NULL,
    service_version VARCHAR(64) NOT NULL,
    rule_version VARCHAR(64) NOT NULL,
    evidence_json CLOB,
    detail CLOB,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE(task_id, attempt_no)
);
CREATE TABLE admin_action_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id BIGINT NOT NULL REFERENCES account(id),
    action_code VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id BIGINT NOT NULL,
    reason CLOB NOT NULL,
    detail_json CLOB,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
CREATE TABLE page_view_event (
    event_id BINARY(16) PRIMARY KEY,
    page_key VARCHAR(100) NOT NULL,
    account_id BIGINT REFERENCES account(id),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
