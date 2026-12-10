ALTER TABLE work_revision ADD COLUMN square_category VARCHAR(24);
CREATE INDEX ix_revision_category ON work_revision(square_category, id);
