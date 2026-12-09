package pl.saldo.auth.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.spy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pl.saldo.auth.domain.PasswordResetTokens;
import pl.saldo.auth.infrastructure.PasswordResetProperties;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class IssuePasswordResetTokenUseCaseTest {

	private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
	private static final String EMAIL = "jan@example.com";
	private static final UUID USER_ID = UUID.randomUUID();

	@Mock
	private UserRepository userRepository;

	private IssuePasswordResetTokenUseCase useCase;

	@BeforeEach
	void setUp() {
		PasswordResetProperties properties = new PasswordResetProperties("http://localhost:3000", Duration.ofMinutes(30));
		useCase = new IssuePasswordResetTokenUseCase(userRepository, properties, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void shouldReturnEmptyWhenNoAccountHasThisAddress() {
		given(userRepository.findForUpdateByEmailIgnoreCase("nobody@example.com")).willReturn(Optional.empty());

		assertThat(useCase.execute("nobody@example.com")).isEmpty();
	}

	@Test
	void shouldStoreOnlyHashAndExpireThirtyMinutesAhead() {
		UserEntity user = user();
		given(userRepository.findForUpdateByEmailIgnoreCase(EMAIL)).willReturn(Optional.of(user));

		PasswordResetNotice notice = useCase.execute(EMAIL).orElseThrow();

		assertThat(notice.userId()).isEqualTo(USER_ID);
		assertThat(notice.email()).isEqualTo(EMAIL);
		assertThat(notice.firstName()).isEqualTo("Jan");
		assertThat(notice.token()).matches("[A-Za-z0-9_-]{43}");
		assertThat(user.getPasswordResetTokenHash()).isEqualTo(PasswordResetTokens.hash(notice.token()));
		assertThat(user.getPasswordResetTokenHash()).isNotEqualTo(notice.token());
		assertThat(user.getPasswordResetExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
		assertThat(user.getUpdatedAt()).isEqualTo(NOW);
	}

	@Test
	void shouldReplaceEarlierTokenWhenIssuedAgain() {
		UserEntity user = user();
		given(userRepository.findForUpdateByEmailIgnoreCase(EMAIL)).willReturn(Optional.of(user));

		PasswordResetNotice first = useCase.execute(EMAIL).orElseThrow();
		PasswordResetNotice second = useCase.execute(EMAIL).orElseThrow();

		assertThat(second.token()).isNotEqualTo(first.token());
		assertThat(user.getPasswordResetTokenHash()).isEqualTo(PasswordResetTokens.hash(second.token()));
		assertThat(user.hasValidPasswordResetToken(PasswordResetTokens.hash(first.token()), NOW)).isFalse();
	}

	// A spy instead of setting the id by field name: the database normally generates it.
	private static UserEntity user() {
		UserEntity user = spy(
				new UserEntity(EMAIL, "old-hash", "Jan", "Kowalski", SupportedCurrency.PLN, NOW.minusSeconds(3600)));
		willReturn(USER_ID).given(user).getId();
		return user;
	}

}
