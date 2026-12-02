package pl.saldo.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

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
import org.springframework.test.util.ReflectionTestUtils;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.user.api.UserResponse;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class UpdateProfileUseCaseTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final Instant CREATED_AT = Instant.parse("2026-11-01T08:00:00Z");
	private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");
	private static final UpdateProfileCommand COMMAND =
			new UpdateProfileCommand("Anna", "Nowak", SupportedCurrency.EUR);

	@Mock
	private UserRepository userRepository;

	private UpdateProfileUseCase useCase;

	@BeforeEach
	void setUp() {
		useCase = new UpdateProfileUseCase(new CurrentUserFinder(userRepository), Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void shouldUpdateNamesCurrencyAndModificationTimeFromClock() {
		UserEntity user = existingUser();

		UserResponse response = useCase.execute(USER_ID, COMMAND);

		assertThat(user.getFirstName()).isEqualTo("Anna");
		assertThat(user.getLastName()).isEqualTo("Nowak");
		assertThat(user.getDefaultCurrency()).isEqualTo(SupportedCurrency.EUR);
		assertThat(user.getUpdatedAt()).isEqualTo(NOW);
		assertThat(response).isEqualTo(new UserResponse(
				USER_ID, "jan.kowalski@example.com", "Anna", "Nowak", SupportedCurrency.EUR, CREATED_AT));
	}

	@Test
	void shouldKeepEmailPasswordHashAndCreationTime() {
		UserEntity user = existingUser();

		useCase.execute(USER_ID, COMMAND);

		assertThat(user.getEmail()).isEqualTo("jan.kowalski@example.com");
		assertThat(user.getPasswordHash()).isEqualTo("stored-hash");
		assertThat(user.getCreatedAt()).isEqualTo(CREATED_AT);
	}

	@Test
	void shouldRejectModificationWhenAuthenticatedUserNoLongerExists() {
		given(userRepository.findForUpdateById(USER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> useCase.execute(USER_ID, COMMAND))
				.isInstanceOf(InsufficientAuthenticationException.class);

		then(userRepository).should().findForUpdateById(USER_ID);
		then(userRepository).shouldHaveNoMoreInteractions();
	}

	private UserEntity existingUser() {
		UserEntity user = new UserEntity(
				"jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN, CREATED_AT);
		ReflectionTestUtils.setField(user, "id", USER_ID);
		given(userRepository.findForUpdateById(USER_ID)).willReturn(Optional.of(user));
		return user;
	}

}
