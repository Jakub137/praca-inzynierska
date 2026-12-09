package pl.saldo.auth.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import pl.saldo.auth.usecase.ConfirmPasswordResetCommand;
import pl.saldo.auth.usecase.ConfirmPasswordResetUseCase;
import pl.saldo.auth.usecase.GetCurrentUserUseCase;
import pl.saldo.auth.usecase.LoginUserCommand;
import pl.saldo.auth.usecase.LoginUserUseCase;
import pl.saldo.auth.usecase.RegisterUserCommand;
import pl.saldo.auth.usecase.RegisterUserUseCase;
import pl.saldo.auth.usecase.RequestPasswordResetCommand;
import pl.saldo.auth.usecase.RequestPasswordResetUseCase;
import pl.saldo.shared.security.UserPrincipal;
import pl.saldo.user.api.UserResponse;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Rejestracja i uwierzytelnianie użytkowników")
public class AuthController {

	private final RegisterUserUseCase registerUserUseCase;
	private final LoginUserUseCase loginUserUseCase;
	private final GetCurrentUserUseCase getCurrentUserUseCase;
	private final RequestPasswordResetUseCase requestPasswordResetUseCase;
	private final ConfirmPasswordResetUseCase confirmPasswordResetUseCase;

	public AuthController(RegisterUserUseCase registerUserUseCase, LoginUserUseCase loginUserUseCase,
			GetCurrentUserUseCase getCurrentUserUseCase, RequestPasswordResetUseCase requestPasswordResetUseCase,
			ConfirmPasswordResetUseCase confirmPasswordResetUseCase) {
		this.registerUserUseCase = registerUserUseCase;
		this.loginUserUseCase = loginUserUseCase;
		this.getCurrentUserUseCase = getCurrentUserUseCase;
		this.requestPasswordResetUseCase = requestPasswordResetUseCase;
		this.confirmPasswordResetUseCase = confirmPasswordResetUseCase;
	}

	@PostMapping("/register")
	@Operation(
			summary = "Rejestracja nowego użytkownika",
			description = "Tworzy konto z walutą domyślną PLN. Odpowiedź nie zawiera hasła ani jego skrótu.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "201",
					description = "Konto zostało utworzone",
					content = @Content(schema = @Schema(implementation = UserResponse.class))),
			@ApiResponse(
					responseCode = "400",
					description = "Nieprawidłowe dane (pusty lub błędny e-mail, hasło niezgodne z polityką, "
							+ "zbyt długie imię lub nazwisko). Lista błędów pól w polu fieldErrors.",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class))),
			@ApiResponse(
					responseCode = "409",
					description = "Adres e-mail jest już zajęty przez inne konto",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterUserCommand command) {
		return ResponseEntity.status(HttpStatus.CREATED).body(registerUserUseCase.execute(command));
	}

	@PostMapping("/login")
	@Operation(
			summary = "Logowanie użytkownika",
			description = "Weryfikuje e-mail i hasło. Zwraca token JWT (Bearer), czas jego ważności w sekundach "
					+ "oraz podstawowe dane użytkownika. Błędny e-mail i błędne hasło dają identyczną odpowiedź.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Zalogowano pomyślnie",
					content = @Content(schema = @Schema(implementation = AuthResponse.class))),
			@ApiResponse(
					responseCode = "400",
					description = "Brak e-maila lub hasła albo przekroczone limity długości. "
							+ "Lista błędów pól w polu fieldErrors.",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Nieprawidłowy adres e-mail lub hasło",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginUserCommand command) {
		return ResponseEntity.ok(AuthResponse.fromResult(loginUserUseCase.execute(command)));
	}

	@GetMapping("/me")
	@Operation(
			summary = "Profil zalogowanego użytkownika",
			description = "Zwraca dane użytkownika powiązanego z tokenem JWT (nagłówek Authorization: Bearer). "
					+ "Służy do odtworzenia sesji po odświeżeniu strony. Odpowiedź nie zawiera hasła ani jego skrótu.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Profil zalogowanego użytkownika",
					content = @Content(schema = @Schema(implementation = UserResponse.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły albo konto już nie istnieje",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<UserResponse> currentUser(@AuthenticationPrincipal UserPrincipal principal) {
		return ResponseEntity.ok(getCurrentUserUseCase.execute(principal.id()));
	}

	@PostMapping("/password-reset/request")
	@Operation(
			summary = "Żądanie resetu hasła",
			description = "Zawsze zwraca 202 z tym samym komunikatem, niezależnie od tego, czy konto istnieje. "
					+ "Wyszukanie konta, zapis jednorazowego tokenu (ważny 30 minut) i wysyłka e-maila z linkiem "
					+ "odbywają się w tle, po wysłaniu odpowiedzi. Ograniczenie: brak limitu liczby żądań dla jednego adresu.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "202",
					description = "Żądanie przyjęte (identyczna odpowiedź dla istniejącego i nieistniejącego adresu)",
					content = @Content(schema = @Schema(implementation = PasswordResetRequestResponse.class))),
			@ApiResponse(
					responseCode = "400",
					description = "Pusty, zbyt długi lub niepoprawny adres e-mail. Lista błędów pól w polu fieldErrors.",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<PasswordResetRequestResponse> requestPasswordReset(
			@Valid @RequestBody RequestPasswordResetCommand command) {
		requestPasswordResetUseCase.execute(command);
		return ResponseEntity.status(HttpStatus.ACCEPTED).body(PasswordResetRequestResponse.accepted());
	}

	@PostMapping("/password-reset/confirm")
	@Operation(
			summary = "Ustawienie nowego hasła z tokenem z e-maila",
			description = "Sprawdza token (jednorazowy, ważny 30 minut), ustawia nowe hasło zgodne z polityką haseł "
					+ "i unieważnia token. Nie loguje użytkownika. Ograniczenie: reset hasła nie odcina sesji, która mogła "
					+ "zostać przejęta; wydane wcześniej tokeny JWT działają do wygaśnięcia (do 24 godzin).")
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Hasło zostało zmienione"),
			@ApiResponse(
					responseCode = "400",
					description = "Token nieprawidłowy, wygasły lub już użyty (pole token w fieldErrors) albo nowe hasło "
							+ "niezgodne z polityką (pole newPassword w fieldErrors).",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<Void> confirmPasswordReset(@Valid @RequestBody ConfirmPasswordResetCommand command) {
		confirmPasswordResetUseCase.execute(command);
		return ResponseEntity.noContent().build();
	}

}
