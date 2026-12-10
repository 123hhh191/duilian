CREATE TABLE account_follow (
    follower_id BIGINT NOT NULL,
    followed_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (follower_id, followed_id),
    FOREIGN KEY (follower_id) REFERENCES account(id),
    FOREIGN KEY (followed_id) REFERENCES account(id),
    CHECK (follower_id <> followed_id)
);
CREATE INDEX ix_following_created ON account_follow(follower_id, created_at, followed_id);
