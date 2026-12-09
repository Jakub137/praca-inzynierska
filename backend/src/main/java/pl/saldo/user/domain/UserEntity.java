package pl.saldo.user.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pl.saldo.currency.domain.SupportedCurrency;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserEntity {

	// Equal to the column defaults in V4__add_user_preferences.sql.
	private static final boolean DEFAULT_BUDGET_ALERTS_ENABLED = true;
	private static final boolean DEFAULT_AI_SUGGESTIONS_ENABLED = true;
	private static final boolean DEFAULT_WEEKLY_EMAIL_DIGEST_ENABLED = false;
	private static final Theme DEFAULT_THEME = Theme.LIGHT;

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@Column(name = "email", nullable = false, length = 150)
	private String email;

	@Column(name = "password_hash", nullable = false, length = 255)
	private String passwordHash;

	@Column(name = "first_name", nullable = false, length = 60)
	private String firstName;

	@Column(name = "last_name", nullable = false, length = 60)
	private String lastName;

	@Enumerated(EnumType.STRING)
	@Column(name = "default_currency", nullable = false, length = 3)
	private SupportedCurrency defaultCurrency;

	@Column(name = "budget_alerts_enabled", nullable = false)
	private boolean budgetAlertsEnabled;

	@Column(name = "ai_suggestions_enabled", nullable = false)
	private boolean aiSuggestionsEnabled;

	@Column(name = "weekly_email_digest_enabled", nullable = false)
	private boolean weeklyEmailDigestEnabled;

	@Enumerated(EnumType.STRING)
	@Column(name = "theme", nullable = false, length = 10)
	private Theme theme;

	@Column(name = "password_reset_token_hash", length = 64)
	private String passwordResetTokenHash;

	@Column(name = "password_reset_expires_at")
	private Instant passwordResetExpiresAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public UserEntity(
			String email,
			String passwordHash,
			String firstName,
			String lastName,
			SupportedCurrency defaultCurrency,
			Instant now) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.firstName = firstName;
		this.lastName = lastName;
		this.defaultCurrency = defaultCurrency;
		this.budgetAlertsEnabled = DEFAULT_BUDGET_ALERTS_ENABLED;
		this.aiSuggestionsEnabled = DEFAULT_AI_SUGGESTIONS_ENABLED;
		this.weeklyEmailDigestEnabled = DEFAULT_WEEKLY_EMAIL_DIGEST_ENABLED;
		this.theme = DEFAULT_THEME;
		this.createdAt = now;
		this.updatedAt = now;
	}

	// The values arrive already validated and trimmed by UpdateProfileCommand.
	public void updateProfile(String firstName, String lastName, SupportedCurrency defaultCurrency, Instant now) {
		this.firstName = firstName;
		this.lastName = lastName;
		this.defaultCurrency = defaultCurrency;
		this.updatedAt = now;
	}

	// Takes an already encoded hash: the entity never sees the raw password.
	public void changePassword(String newPasswordHash, Instant now) {
		this.passwordHash = newPasswordHash;
		this.updatedAt = now;
	}

	// A new request replaces any earlier token, so only the newest link works.
	public void startPasswordReset(String tokenHash, Instant expiresAt, Instant now) {
		this.passwordResetTokenHash = tokenHash;
		this.passwordResetExpiresAt = expiresAt;
		this.updatedAt = now;
	}

	// Valid only while a token is stored, it is the given one and its expiry instant has not been reached.
	public boolean hasValidPasswordResetToken(String tokenHash, Instant now) {
		return passwordResetTokenHash != null
				&& passwordResetTokenHash.equals(tokenHash)
				&& now.isBefore(passwordResetExpiresAt);
	}

	// Single use: the new password hash is stored and the token is cleared in the same change.
	public void completePasswordReset(String newPasswordHash, Instant now) {
		changePassword(newPasswordHash, now);
		this.passwordResetTokenHash = null;
		this.passwordResetExpiresAt = null;
	}

	// The values arrive already validated by UpdatePreferencesCommand.
	public void updatePreferences(
			boolean budgetAlertsEnabled,
			boolean aiSuggestionsEnabled,
			boolean weeklyEmailDigestEnabled,
			Theme theme,
			Instant now) {
		this.budgetAlertsEnabled = budgetAlertsEnabled;
		this.aiSuggestionsEnabled = aiSuggestionsEnabled;
		this.weeklyEmailDigestEnabled = weeklyEmailDigestEnabled;
		this.theme = theme;
		this.updatedAt = now;
	}

}
