package pl.saldo.auth.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import pl.saldo.auth.domain.InvalidPasswordResetTokenException;
import pl.saldo.auth.domain.PasswordResetTokens;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class ConfirmPasswordResetUseCaseTest {

	private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
	private static final String TOKEN = "token-value";
	private static final String TOKEN_HASH = PasswordResetTokens.hash(TOKEN);
	private static final String NEW_PASSWORD = "Nowe!Haslo2";

	@Mock
	private UserRepository userRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	private ConfirmPasswordResetUseCase useCase;

	@BeforeEach
	void setUp() {
		useCase = new ConfirmPasswordResetUseCase(userRepository, passwordEncoder, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void shouldStoreEncodedPasswordAndClearToken() {
		UserEntity user = userWithToken(TOKEN_HASH, NOW.plusSeconds(60));
		given(userRepository.findForUpdateByPasswordResetTokenHash(TOKEN_HASH)).willReturn(Optional.of(user));
		given(passwordEncoder.encode(NEW_PASSWORD)).willReturn("new-hash");

		useCase.execute(new ConfirmPasswordResetCommand(TOKEN, NEW_PASSWORD));

		assertThat(user.getPasswordHash()).isEqualTo("new-hash");
		assertThat(user.getPasswordResetTokenHash()).isNull();
		assertThat(user.getPasswordResetExpiresAt()).isNull();
		assertThat(user.getUpdatedAt()).isEqualTo(NOW);
	}

	@Test
	void shouldRejectUnknownTokenWithoutTouchingThePassword() {
		given(userRepository.findForUpdateByPasswordResetTokenHash(TOKEN_HASH)).willReturn(Optional.empty());

		assertThatThrownBy(() -> useCase.execute(new ConfirmPasswordResetCommand(TOKEN, NEW_PASSWORD)))
				.isInstanceOf(InvalidPasswordResetTokenException.class);

		then(passwordEncoder).shouldHaveNoInteractions();
	}

	@Test
	void shouldRejectTokenAtItsExpiryInstantAndKeepPassword() {
		UserEntity user = userWithToken(TOKEN_HASH, NOW);
		given(userRepository.findForUpdateByPasswordResetTokenHash(TOKEN_HASH)).willReturn(Optional.of(user));

		assertThatThrownBy(() -> useCase.execute(new ConfirmPasswordResetCommand(TOKEN, NEW_PASSWORD)))
				.isInstanceOf(InvalidPasswordResetTokenException.class);

		assertThat(user.getPasswordHash()).isEqualTo("old-hash");
		then(passwordEncoder).shouldHaveNoInteractions();
	}

	@Test
	void shouldRejectWhenLockedRowHoldsDifferentToken() {
		UserEntity user = userWithToken(PasswordResetTokens.hash("other-token"), NOW.plusSeconds(60));
		given(userRepository.findForUpdateByPasswordResetTokenHash(TOKEN_HASH)).willReturn(Optional.of(user));

		assertThatThrownBy(() -> useCase.execute(new ConfirmPasswordResetCommand(TOKEN, NEW_PASSWORD)))
				.isInstanceOf(InvalidPasswordResetTokenException.class);

		assertThat(user.getPasswordHash()).isEqualTo("old-hash");
		then(passwordEncoder).shouldHaveNoInteractions();
	}

	private static UserEntity userWithToken(String tokenHash, Instant expiresAt) {
		UserEntity user = new UserEntity(
				"jan@example.com", "old-hash", "Jan", "Kowalski", SupportedCurrency.PLN, NOW.minusSeconds(3600));
		user.startPasswordReset(tokenHash, expiresAt, NOW.minusSeconds(60));
		return user;
	}

}
