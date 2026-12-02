package pl.saldo.user.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.config.ClockConfiguration;
import pl.saldo.shared.error.ApiFieldError;
import pl.saldo.shared.security.JwtService;
import pl.saldo.shared.security.SecurityConfiguration;
import pl.saldo.shared.security.UserPrincipal;
import pl.saldo.user.domain.InvalidPasswordChangeException;
import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;
import pl.saldo.user.usecase.ChangePasswordCommand;
import pl.saldo.user.usecase.ChangePasswordUseCase;
import pl.saldo.user.usecase.GetPreferencesUseCase;
import pl.saldo.user.usecase.UpdatePreferencesCommand;
import pl.saldo.user.usecase.UpdatePreferencesUseCase;
import pl.saldo.user.usecase.UpdateProfileCommand;
import pl.saldo.user.usecase.UpdateProfileUseCase;

@WebMvcTest(UserController.class)
@Import({ ClockConfiguration.class, SecurityConfiguration.class })
class UserControllerTest {

	private static final String PROFILE_URI = "/api/v1/users/profile";
	private static final String PASSWORD_URI = "/api/v1/users/password";
	private static final String PASSWORD_BODY = """
			{"currentPassword": "Stare!Haslo1", "newPassword": "Nowe!Haslo2"}""";
	private static final ChangePasswordCommand PASSWORD_COMMAND =
			new ChangePasswordCommand("Stare!Haslo1", "Nowe!Haslo2");
	private static final String TOKEN = "jwt-value";
	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final Instant CREATED_AT = Instant.parse("2026-11-01T08:00:00Z");
	private static final String VALID_BODY = """
			{"firstName": "Anna", "lastName": "Nowak", "defaultCurrency": "EUR"}""";
	private static final UpdateProfileCommand VALID_COMMAND =
			new UpdateProfileCommand("Anna", "Nowak", SupportedCurrency.EUR);
	private static final UserResponse RESPONSE = new UserResponse(
			USER_ID, "jan.kowalski@example.com", "Anna", "Nowak", SupportedCurrency.EUR, CREATED_AT);
	private static final String PREFERENCES_URI = "/api/v1/users/preferences";
	private static final String PREFERENCES_BODY = """
			{"budgetAlertsEnabled": false, "aiSuggestionsEnabled": true,
			"weeklyEmailDigestEnabled": true, "theme": "DARK"}""";
	private static final UpdatePreferencesCommand PREFERENCES_COMMAND =
			new UpdatePreferencesCommand(false, true, true, Theme.DARK);
	private static final PreferencesResponse PREFERENCES_RESPONSE =
			new PreferencesResponse(false, true, true, Theme.DARK);

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private UpdateProfileUseCase updateProfileUseCase;

	@MockitoBean
	private ChangePasswordUseCase changePasswordUseCase;

	@MockitoBean
	private GetPreferencesUseCase getPreferencesUseCase;

	@MockitoBean
	private UpdatePreferencesUseCase updatePreferencesUseCase;

	@MockitoBean
	private JwtService jwtService;

	@MockitoBean
	private UserRepository userRepository;

	@Test
	void shouldReturn200WithUpdatedProfileWithoutPasswordData() {
		authenticate();
		given(updateProfileUseCase.execute(USER_ID, VALID_COMMAND)).willReturn(RESPONSE);

		MvcTestResult result = update(VALID_BODY);

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$.id").isEqualTo(USER_ID.toString());
		assertThat(result).bodyJson().extractingPath("$.email").isEqualTo("jan.kowalski@example.com");
		assertThat(result).bodyJson().extractingPath("$.firstName").isEqualTo("Anna");
		assertThat(result).bodyJson().extractingPath("$.lastName").isEqualTo("Nowak");
		assertThat(result).bodyJson().extractingPath("$.defaultCurrency").isEqualTo("EUR");
		assertThat(result).bodyJson().doesNotHavePath("$.password");
		assertThat(result).bodyJson().doesNotHavePath("$.passwordHash");
	}

	@Test
	void shouldTakeUserIdOnlyFromTokenAndIgnoreIdsInBody() {
		authenticate();
		given(updateProfileUseCase.execute(USER_ID, VALID_COMMAND)).willReturn(RESPONSE);

		MvcTestResult result = update("""
				{"id": "22222222-2222-2222-2222-222222222222", "userId": "22222222-2222-2222-2222-222222222222",
				"firstName": "Anna", "lastName": "Nowak", "defaultCurrency": "EUR"}""");

		assertThat(result).hasStatus(HttpStatus.OK);
		then(updateProfileUseCase).should().execute(USER_ID, VALID_COMMAND);
	}

	@Test
	void shouldReturn401WithoutTokenAndNotCallUseCase() {
		MvcTestResult result = mvc.put().uri(PROFILE_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content(VALID_BODY)
				.exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(updateProfileUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn401WhenUseCaseRejectsMissingAccount() {
		authenticate();
		given(updateProfileUseCase.execute(USER_ID, VALID_COMMAND))
				.willThrow(new InsufficientAuthenticationException("Authenticated user no longer exists"));

		MvcTestResult result = update(VALID_BODY);

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Brak autoryzacji");
		assertThat(result).bodyText().doesNotContain("no longer exists");
	}

	@Test
	void shouldReturn400WithFieldErrorsForInvalidProfile() {
		authenticate();

		MvcTestResult result = update("""
				{"firstName": "   ", "lastName": "%s"}""".formatted("a".repeat(61)));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors").asArray().hasSize(3);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("defaultCurrency");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[1].field").isEqualTo("firstName");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[2].field").isEqualTo("lastName");
		then(updateProfileUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn400ForUnsupportedCurrency() {
		authenticate();

		MvcTestResult result = update("""
				{"firstName": "Anna", "lastName": "Nowak", "defaultCurrency": "JPY"}""");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Nieprawidłowe żądanie");
		then(updateProfileUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn204WithoutBodyAndUseUserIdFromToken() {
		authenticate();

		MvcTestResult result = changePassword(PASSWORD_BODY);

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(result).bodyText().isEmpty();
		then(changePasswordUseCase).should().execute(USER_ID, PASSWORD_COMMAND);
	}

	@Test
	void shouldReturn400WithFieldErrorWhenUseCaseRejectsPassword() {
		authenticate();
		willThrow(new InvalidPasswordChangeException(
				List.of(new ApiFieldError("currentPassword", "Obecne hasło jest nieprawidłowe"))))
				.given(changePasswordUseCase).execute(USER_ID, PASSWORD_COMMAND);

		MvcTestResult result = changePassword(PASSWORD_BODY);

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors").asArray().hasSize(1);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("currentPassword");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].message")
				.isEqualTo("Obecne hasło jest nieprawidłowe");
	}

	@Test
	void shouldReturn400ForWeakNewPasswordWithoutEchoingPasswords() {
		authenticate();

		MvcTestResult result = changePassword("""
				{"currentPassword": "Stare!Haslo1", "newPassword": "slabe-haslo-xyz"}""");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors").asArray().hasSize(2);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("newPassword");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[1].field").isEqualTo("newPassword");
		assertThat(result).bodyText().doesNotContain("slabe-haslo-xyz", "Stare!Haslo1");
		then(changePasswordUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn401ForPasswordChangeWithoutToken() {
		MvcTestResult result = mvc.put().uri(PASSWORD_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content(PASSWORD_BODY)
				.exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(changePasswordUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn200WithPreferencesOnGet() {
		authenticate();
		given(getPreferencesUseCase.execute(USER_ID)).willReturn(PREFERENCES_RESPONSE);

		MvcTestResult result = getPreferences();

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$.budgetAlertsEnabled").isEqualTo(false);
		assertThat(result).bodyJson().extractingPath("$.aiSuggestionsEnabled").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.weeklyEmailDigestEnabled").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.theme").isEqualTo("DARK");
		assertThat(result).bodyJson().doesNotHavePath("$.id");
		assertThat(result).bodyJson().doesNotHavePath("$.userId");
	}

	@Test
	void shouldReturn401ForGetPreferencesWithoutToken() {
		MvcTestResult result = mvc.get().uri(PREFERENCES_URI).exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(getPreferencesUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn401ForGetPreferencesWhenUseCaseRejectsMissingAccount() {
		authenticate();
		given(getPreferencesUseCase.execute(USER_ID))
				.willThrow(new InsufficientAuthenticationException("Authenticated user no longer exists"));

		MvcTestResult result = getPreferences();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Brak autoryzacji");
		assertThat(result).bodyText().doesNotContain("no longer exists");
	}

	@Test
	void shouldReturn200WithUpdatedPreferences() {
		authenticate();
		given(updatePreferencesUseCase.execute(USER_ID, PREFERENCES_COMMAND)).willReturn(PREFERENCES_RESPONSE);

		MvcTestResult result = updatePreferences(PREFERENCES_BODY);

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$.budgetAlertsEnabled").isEqualTo(false);
		assertThat(result).bodyJson().extractingPath("$.weeklyEmailDigestEnabled").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.theme").isEqualTo("DARK");
		assertThat(result).bodyJson().doesNotHavePath("$.userId");
	}

	@Test
	void shouldTakeUserIdOnlyFromTokenForPreferencesAndIgnoreIdsInBody() {
		authenticate();
		given(updatePreferencesUseCase.execute(USER_ID, PREFERENCES_COMMAND)).willReturn(PREFERENCES_RESPONSE);

		MvcTestResult result = updatePreferences("""
				{"id": "22222222-2222-2222-2222-222222222222", "userId": "22222222-2222-2222-2222-222222222222",
				"budgetAlertsEnabled": false, "aiSuggestionsEnabled": true,
				"weeklyEmailDigestEnabled": true, "theme": "DARK"}""");

		assertThat(result).hasStatus(HttpStatus.OK);
		then(updatePreferencesUseCase).should().execute(USER_ID, PREFERENCES_COMMAND);
	}

	@Test
	void shouldReturn401ForPutPreferencesWithoutToken() {
		MvcTestResult result = mvc.put().uri(PREFERENCES_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content(PREFERENCES_BODY)
				.exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(updatePreferencesUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn401ForPutPreferencesWhenUseCaseRejectsMissingAccount() {
		authenticate();
		given(updatePreferencesUseCase.execute(USER_ID, PREFERENCES_COMMAND))
				.willThrow(new InsufficientAuthenticationException("Authenticated user no longer exists"));

		MvcTestResult result = updatePreferences(PREFERENCES_BODY);

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Brak autoryzacji");
	}

	@Test
	void shouldReturn400WithSortedFieldErrorsForMissingPreferences() {
		authenticate();

		MvcTestResult result = updatePreferences("{}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors").asArray().hasSize(4);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("aiSuggestionsEnabled");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[1].field").isEqualTo("budgetAlertsEnabled");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[2].field").isEqualTo("theme");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[3].field").isEqualTo("weeklyEmailDigestEnabled");
		then(updatePreferencesUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn400ForUnknownTheme() {
		authenticate();

		MvcTestResult result = updatePreferences("""
				{"budgetAlertsEnabled": true, "aiSuggestionsEnabled": true,
				"weeklyEmailDigestEnabled": false, "theme": "BLUE"}""");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Nieprawidłowe żądanie");
		then(updatePreferencesUseCase).shouldHaveNoInteractions();
	}

	private MvcTestResult getPreferences() {
		return mvc.get().uri(PREFERENCES_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.exchange();
	}

	private MvcTestResult updatePreferences(String body) {
		return mvc.put().uri(PREFERENCES_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.exchange();
	}

	private MvcTestResult changePassword(String body) {
		return mvc.put().uri(PASSWORD_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.exchange();
	}

	private MvcTestResult update(String body) {
		return mvc.put().uri(PROFILE_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.exchange();
	}

	private void authenticate() {
		UserEntity entity = new UserEntity(
				"jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN, CREATED_AT);
		ReflectionTestUtils.setField(entity, "id", USER_ID);
		given(jwtService.extractUserId(TOKEN)).willReturn(USER_ID);
		given(userRepository.findById(USER_ID)).willReturn(Optional.of(entity));
		given(jwtService.isTokenValid(eq(TOKEN), any(UserPrincipal.class))).willReturn(true);
	}

}
