package pl.saldo.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class CurrentUserFinderTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

	@Mock
	private UserRepository userRepository;

	private CurrentUserFinder finder;

	@BeforeEach
	void setUp() {
		finder = new CurrentUserFinder(userRepository);
	}

	@Test
	void shouldReturnUserWithoutLocking() {
		UserEntity user = user();
		given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));

		assertThat(finder.find(USER_ID)).isSameAs(user);

		then(userRepository).should(never()).findForUpdateById(USER_ID);
	}

	@Test
	void shouldReturnUserThroughLockingQuery() {
		UserEntity user = user();
		given(userRepository.findForUpdateById(USER_ID)).willReturn(Optional.of(user));

		assertThat(finder.findForUpdate(USER_ID)).isSameAs(user);

		then(userRepository).should(never()).findById(USER_ID);
	}

	@Test
	void shouldReportMissingAccountAsAuthenticationFailure() {
		given(userRepository.findById(USER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> finder.find(USER_ID))
				.isInstanceOf(InsufficientAuthenticationException.class)
				.hasMessage("Authenticated user no longer exists");
	}

	@Test
	void shouldReportMissingAccountFromLockingQueryAsAuthenticationFailure() {
		given(userRepository.findForUpdateById(USER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> finder.findForUpdate(USER_ID))
				.isInstanceOf(InsufficientAuthenticationException.class)
				.hasMessage("Authenticated user no longer exists");
	}

	private static UserEntity user() {
		return new UserEntity(
				"jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN, NOW);
	}

}
