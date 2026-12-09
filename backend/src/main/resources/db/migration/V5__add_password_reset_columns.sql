-- The token itself is never stored: only its SHA-256 hash (64 hex characters).
ALTER TABLE users
	ADD COLUMN password_reset_token_hash VARCHAR(64),
	ADD COLUMN password_reset_expires_at TIMESTAMPTZ,
	ADD CONSTRAINT uq_users_password_reset_token_hash UNIQUE (password_reset_token_hash),
	ADD CONSTRAINT chk_users_password_reset_pair
		CHECK ((password_reset_token_hash IS NULL) = (password_reset_expires_at IS NULL));
