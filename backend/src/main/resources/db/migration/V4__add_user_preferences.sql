-- Defaults must stay equal to the constants in UserEntity (UserRepositoryTest checks it).
ALTER TABLE users
	ADD COLUMN budget_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
	ADD COLUMN ai_suggestions_enabled BOOLEAN NOT NULL DEFAULT TRUE,
	ADD COLUMN weekly_email_digest_enabled BOOLEAN NOT NULL DEFAULT FALSE,
	ADD COLUMN theme VARCHAR(10) NOT NULL DEFAULT 'LIGHT',
	ADD CONSTRAINT chk_users_theme CHECK (theme IN ('LIGHT', 'DARK', 'SYSTEM'));
