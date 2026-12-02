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
import pl.saldo.user.api.PreferencesResponse;
import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class GetPreferencesUseCaseTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final Instant CREATED_AT = Instant.parse("2026-11-01T08:00:00Z");

	@Mock
	private UserRepository userRepository;

	private GetPreferencesUseCase useCase;

	@BeforeEach
	void setUp() {
		useCase = new GetPreferencesUseCase(new CurrentUserFinder(userRepository));
	}

	@Test
	void shouldReturnDefaultsOfNewUserWithoutLocking() {
		UserEntity user = new UserEntity(
				"jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN, CREATED_AT);
		given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));

		PreferencesResponse response = useCase.execute(USER_ID);

		assertThat(response).isEqualTo(new PreferencesResponse(true, true, false, Theme.LIGHT));
		then(userRepository).should(never()).findForUpdateById(USER_ID);
	}

	@Test
	void shouldRejectReadWhenAuthenticatedUserNoLongerExists() {
		given(userRepository.findById(USER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> useCase.execute(USER_ID))
				.isInstanceOf(InsufficientAuthenticationException.class);
	}

}
