package pl.saldo.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import pl.saldo.auth.domain.InvalidPasswordResetTokenException;
import pl.saldo.auth.usecase.ConfirmPasswordResetCommand;
import pl.saldo.auth.usecase.ConfirmPasswordResetUseCase;
import pl.saldo.auth.usecase.GetCurrentUserUseCase;
import pl.saldo.auth.usecase.LoginUserUseCase;
import pl.saldo.auth.usecase.RegisterUserUseCase;
import pl.saldo.auth.usecase.RequestPasswordResetCommand;
import pl.saldo.auth.usecase.RequestPasswordResetUseCase;
import pl.saldo.shared.config.ClockConfiguration;
import pl.saldo.shared.security.JwtService;
import pl.saldo.shared.security.SecurityConfiguration;
import pl.saldo.user.infrastructure.UserRepository;

// None of the requests carries a JWT: the two endpoints are public.
@WebMvcTest(AuthController.class)
@Import({ ClockConfiguration.class, SecurityConfiguration.class })
class PasswordResetControllerTest {

	private static final String REQUEST_URI = "/api/v1/auth/password-reset/request";
	private static final String CONFIRM_URI = "/api/v1/auth/password-reset/confirm";
	private static final String EMAIL = "jan.kowalski@example.com";
	private static final String TOKEN = "t".repeat(43);
	private static final String PASSWORD = "Nowe!Haslo2";

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private RequestPasswordResetUseCase requestPasswordResetUseCase;

	@MockitoBean
	private ConfirmPasswordResetUseCase confirmPasswordResetUseCase;

	@MockitoBean
	private RegisterUserUseCase registerUserUseCase;

	@MockitoBean
	private LoginUserUseCase loginUserUseCase;

	@MockitoBean
	private GetCurrentUserUseCase getCurrentUserUseCase;

	@MockitoBean
	private JwtService jwtService;

	@MockitoBean
	private UserRepository userRepository;

	@Test
	void shouldReturn202WithGenericMessageAndHandOverTheCommand() {
		MvcTestResult result = post(REQUEST_URI, requestJson(EMAIL));

		assertThat(result).hasStatus(HttpStatus.ACCEPTED);
		assertThat(result).bodyJson().extractingPath("$.message").isEqualTo(
				"Jeżeli podany adres e-mail znajduje się w naszej bazie, wysłano link do resetowania hasła.");
		then(requestPasswordResetUseCase).should().execute(new RequestPasswordResetCommand(EMAIL));
	}

	@Test
	void shouldTrimEmailBeforeCallingTheUseCase() {
		MvcTestResult result = post(REQUEST_URI, requestJson("  " + EMAIL + "  "));

		assertThat(result).hasStatus(HttpStatus.ACCEPTED);
		then(requestPasswordResetUseCase).should().execute(new RequestPasswordResetCommand(EMAIL));
	}

	@Test
	void shouldReturn400WithFieldErrorForInvalidEmailAndNotCallTheUseCase() {
		MvcTestResult result = post(REQUEST_URI, requestJson("not-an-email"));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("email");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].message")
				.isEqualTo("Podaj poprawny adres e-mail, np. jan@example.com");
		then(requestPasswordResetUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn400WhenEmailIsMissing() {
		MvcTestResult result = post(REQUEST_URI, "{}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("email");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].message").isEqualTo("Adres e-mail jest wymagany");
		then(requestPasswordResetUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldReturn204WithEmptyBodyWhenPasswordIsReset() {
		MvcTestResult result = post(CONFIRM_URI, confirmJson(TOKEN, PASSWORD));

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(result).bodyText().isEmpty();
		then(confirmPasswordResetUseCase).should().execute(new ConfirmPasswordResetCommand(TOKEN, PASSWORD));
	}

	@Test
	void shouldReturn400WithTokenFieldErrorWhenTokenIsNotValid() {
		willThrow(new InvalidPasswordResetTokenException()).given(confirmPasswordResetUseCase)
				.execute(any(ConfirmPasswordResetCommand.class));

		MvcTestResult result = post(CONFIRM_URI, confirmJson(TOKEN, PASSWORD));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("token");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].message")
				.isEqualTo(InvalidPasswordResetTokenException.MESSAGE);
		assertThat(result).bodyJson().hasPath("$.timestamp");
		assertThat(result).bodyText().doesNotContain(TOKEN, PASSWORD);
	}

	@Test
	void shouldReturn400WithPasswordPolicyErrorsAndNotCallTheUseCase() {
		MvcTestResult result = post(CONFIRM_URI, confirmJson(TOKEN, "abc"));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[*].field").asArray().containsOnly("newPassword");
		assertThat(result).bodyText().doesNotContain("abc");
		then(confirmPasswordResetUseCase).shouldHaveNoInteractions();
	}

	private MvcTestResult post(String uri, String body) {
		return mvc.post().uri(uri)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.exchange();
	}

	private static String requestJson(String email) {
		return """
				{"email":"%s"}""".formatted(email);
	}

	private static String confirmJson(String token, String newPassword) {
		return """
				{"token":"%s","newPassword":"%s"}""".formatted(token, newPassword);
	}

}
