package pl.saldo.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.list;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.error.ApiFieldError;
import pl.saldo.user.domain.InvalidPasswordChangeException;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class ChangePasswordUseCaseTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final Instant CREATED_AT = Instant.parse("2026-11-01T08:00:00Z");
	private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");
	private static final String CURRENT = "Stare!Haslo1";
	private static final String NEW = "Nowe!Haslo2";
	private static final String STORED_HASH = "stored-hash";
	private static final String NEW_HASH = "new-hash";
	private static final ChangePasswordCommand COMMAND = new ChangePasswordCommand(CURRENT, NEW);

	@Mock
	private UserRepository userRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	private ChangePasswordUseCase useCase;

	@BeforeEach
	void setUp() {
		useCase = new ChangePasswordUseCase(
				new CurrentUserFinder(userRepository), passwordEncoder, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void shouldStoreHashOfNewPasswordAndModificationTimeFromClock() {
		UserEntity user = existingUser();
		given(passwordEncoder.matches(CURRENT, STORED_HASH)).willReturn(true);
		given(passwordEncoder.encode(NEW)).willReturn(NEW_HASH);

		useCase.execute(USER_ID, COMMAND);

		assertThat(user.getPasswordHash()).isEqualTo(NEW_HASH);
		assertThat(user.getUpdatedAt()).isEqualTo(NOW);
		assertThat(user.getCreatedAt()).isEqualTo(CREATED_AT);
	}

	@Test
	void shouldRejectWrongCurrentPasswordWithoutEncodingNewOne() {
		UserEntity user = existingUser();
		given(passwordEncoder.matches(CURRENT, STORED_HASH)).willReturn(false);

		assertThatThrownBy(() -> useCase.execute(USER_ID, COMMAND))
				.asInstanceOf(type(InvalidPasswordChangeException.class))
				.extracting(InvalidPasswordChangeException::getFieldErrors, list(ApiFieldError.class))
				.containsExactly(new ApiFieldError("currentPassword", "Obecne hasło jest nieprawidłowe"));

		assertUnchanged(user);
		then(passwordEncoder).should(never()).encode(anyString());
	}

	// The matches stub also guards the order: with strict stubs the test fails if equality is checked first.
	@Test
	void shouldRejectNewPasswordEqualToCurrentOnlyAfterVerifyingIt() {
		UserEntity user = existingUser();
		given(passwordEncoder.matches(CURRENT, STORED_HASH)).willReturn(true);

		assertThatThrownBy(() -> useCase.execute(USER_ID, new ChangePasswordCommand(CURRENT, CURRENT)))
				.asInstanceOf(type(InvalidPasswordChangeException.class))
				.extracting(InvalidPasswordChangeException::getFieldErrors, list(ApiFieldError.class))
				.containsExactly(new ApiFieldError("newPassword", "Nowe hasło musi różnić się od obecnego"));

		assertUnchanged(user);
		then(passwordEncoder).should().matches(CURRENT, STORED_HASH);
		then(passwordEncoder).shouldHaveNoMoreInteractions();
	}

	@Test
	void shouldRejectChangeWhenAuthenticatedUserNoLongerExists() {
		given(userRepository.findForUpdateById(USER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> useCase.execute(USER_ID, COMMAND))
				.isInstanceOf(InsufficientAuthenticationException.class);

		then(passwordEncoder).shouldHaveNoInteractions();
	}

	private UserEntity existingUser() {
		UserEntity user = new UserEntity(
				"jan.kowalski@example.com", STORED_HASH, "Jan", "Kowalski", SupportedCurrency.PLN, CREATED_AT);
		given(userRepository.findForUpdateById(USER_ID)).willReturn(Optional.of(user));
		return user;
	}

	private static void assertUnchanged(UserEntity user) {
		assertThat(user.getPasswordHash()).isEqualTo(STORED_HASH);
		assertThat(user.getUpdatedAt()).isEqualTo(CREATED_AT);
	}

}
