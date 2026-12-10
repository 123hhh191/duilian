CREATE TABLE zodiac_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    zodiac_code VARCHAR(12) NOT NULL UNIQUE,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    current_version_id BIGINT,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (enabled = FALSE OR current_version_id IS NOT NULL)
);

CREATE TABLE template_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_id BIGINT NOT NULL REFERENCES zodiac_template(id),
    version_no INT NOT NULL,
    asset_key VARCHAR(512) NOT NULL,
    asset_sha256 BINARY(32) NOT NULL,
    canvas_width INT NOT NULL,
    canvas_height INT NOT NULL,
    layout_version VARCHAR(64) NOT NULL,
    layout_json CLOB NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (template_id, version_no),
    UNIQUE (template_id, id),
    CHECK (canvas_width > 0 AND canvas_height > 0)
);

ALTER TABLE zodiac_template ADD CONSTRAINT fk_local_template_current
    FOREIGN KEY (id, current_version_id) REFERENCES template_version(template_id, id);

ALTER TABLE work_revision ADD CONSTRAINT fk_local_revision_template
    FOREIGN KEY (template_version_id) REFERENCES template_version(id);
