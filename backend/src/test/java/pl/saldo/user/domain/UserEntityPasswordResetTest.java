package pl.saldo.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import pl.saldo.currency.domain.SupportedCurrency;

class UserEntityPasswordResetTest {

	private static final Instant CREATED_AT = Instant.parse("2026-12-01T08:00:00Z");
	private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
	private static final Instant EXPIRES_AT = NOW.plus(Duration.ofMinutes(30));
	private static final String HASH = "a".repeat(64);

	@Test
	void shouldStoreHashAndExpiryAndTouchUpdatedAtWhenResetStarts() {
		UserEntity user = newUser();

		user.startPasswordReset(HASH, EXPIRES_AT, NOW);

		assertThat(user.getPasswordResetTokenHash()).isEqualTo(HASH);
		assertThat(user.getPasswordResetExpiresAt()).isEqualTo(EXPIRES_AT);
		assertThat(user.getUpdatedAt()).isEqualTo(NOW);
		assertThat(user.getCreatedAt()).isEqualTo(CREATED_AT);
	}

	@Test
	void shouldReplaceEarlierTokenWhenResetStartsAgain() {
		UserEntity user = newUser();
		user.startPasswordReset(HASH, EXPIRES_AT, NOW);
		String newerHash = "b".repeat(64);

		user.startPasswordReset(newerHash, EXPIRES_AT.plusSeconds(60), NOW.plusSeconds(60));

		assertThat(user.hasValidPasswordResetToken(HASH, NOW)).isFalse();
		assertThat(user.hasValidPasswordResetToken(newerHash, NOW)).isTrue();
	}

	@Test
	void shouldAcceptMatchingTokenBeforeExpiry() {
		UserEntity user = newUser();
		user.startPasswordReset(HASH, EXPIRES_AT, NOW);

		assertThat(user.hasValidPasswordResetToken(HASH, EXPIRES_AT.minusSeconds(1))).isTrue();
	}

	@Test
	void shouldRejectTokenAtTheExpiryInstant() {
		UserEntity user = newUser();
		user.startPasswordReset(HASH, EXPIRES_AT, NOW);

		assertThat(user.hasValidPasswordResetToken(HASH, EXPIRES_AT)).isFalse();
	}

	@Test
	void shouldRejectOtherHash() {
		UserEntity user = newUser();
		user.startPasswordReset(HASH, EXPIRES_AT, NOW);

		assertThat(user.hasValidPasswordResetToken("b".repeat(64), NOW)).isFalse();
	}

	@Test
	void shouldRejectAnyTokenWhenNoResetWasStarted() {
		assertThat(newUser().hasValidPasswordResetToken(HASH, NOW)).isFalse();
	}

	@Test
	void shouldStoreNewPasswordAndClearTokenWhenResetCompletes() {
		UserEntity user = newUser();
		user.startPasswordReset(HASH, EXPIRES_AT, NOW);
		Instant completedAt = NOW.plusSeconds(5);

		user.completePasswordReset("new-hash", completedAt);

		assertThat(user.getPasswordHash()).isEqualTo("new-hash");
		assertThat(user.getPasswordResetTokenHash()).isNull();
		assertThat(user.getPasswordResetExpiresAt()).isNull();
		assertThat(user.getUpdatedAt()).isEqualTo(completedAt);
		assertThat(user.hasValidPasswordResetToken(HASH, NOW)).isFalse();
	}

	private static UserEntity newUser() {
		return new UserEntity("jan@example.com", "old-hash", "Jan", "Kowalski", SupportedCurrency.PLN, CREATED_AT);
	}

}
