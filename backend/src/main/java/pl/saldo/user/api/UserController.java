package pl.saldo.user.api;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
import pl.saldo.shared.security.UserPrincipal;
import pl.saldo.user.usecase.ChangePasswordCommand;
import pl.saldo.user.usecase.ChangePasswordUseCase;
import pl.saldo.user.usecase.GetPreferencesUseCase;
import pl.saldo.user.usecase.UpdatePreferencesCommand;
import pl.saldo.user.usecase.UpdatePreferencesUseCase;
import pl.saldo.user.usecase.UpdateProfileCommand;
import pl.saldo.user.usecase.UpdateProfileUseCase;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Konto zalogowanego użytkownika")
public class UserController {

	private final UpdateProfileUseCase updateProfileUseCase;
	private final ChangePasswordUseCase changePasswordUseCase;
	private final GetPreferencesUseCase getPreferencesUseCase;
	private final UpdatePreferencesUseCase updatePreferencesUseCase;

	public UserController(UpdateProfileUseCase updateProfileUseCase, ChangePasswordUseCase changePasswordUseCase,
			GetPreferencesUseCase getPreferencesUseCase, UpdatePreferencesUseCase updatePreferencesUseCase) {
		this.updateProfileUseCase = updateProfileUseCase;
		this.changePasswordUseCase = changePasswordUseCase;
		this.getPreferencesUseCase = getPreferencesUseCase;
		this.updatePreferencesUseCase = updatePreferencesUseCase;
	}

	@PutMapping("/profile")
	@Operation(
			summary = "Aktualizacja profilu",
			description = "Zastępuje imię, nazwisko i walutę domyślną zalogowanego użytkownika (wszystkie trzy pola "
					+ "są wymagane). Konto wskazuje wyłącznie token JWT. Adresu e-mail i hasła nie można tu zmienić, "
					+ "a dodatkowe pola w żądaniu są ignorowane. Zmiana waluty domyślnej nie przelicza zapisanych kwot.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Profil po zmianie",
					content = @Content(schema = @Schema(implementation = UserResponse.class))),
			@ApiResponse(
					responseCode = "400",
					description = "Błędne imię, nazwisko albo brak waluty (fieldErrors) lub nieznany kod waluty",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły albo konto już nie istnieje",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<UserResponse> updateProfile(@AuthenticationPrincipal UserPrincipal principal,
			@Valid @RequestBody UpdateProfileCommand command) {
		return ResponseEntity.ok(updateProfileUseCase.execute(principal.id(), command));
	}

	@PutMapping("/password")
	@Operation(
			summary = "Zmiana hasła",
			description = "Zmienia hasło zalogowanego użytkownika po sprawdzeniu obecnego hasła. Nowe hasło: od 8 do "
					+ "64 znaków, co najmniej jedna cyfra, wielka litera i znak specjalny, inne niż obecne. Konto "
					+ "wskazuje wyłącznie token JWT. Wydane wcześniej tokeny działają do wygaśnięcia.")
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Hasło zmienione", content = @Content),
			@ApiResponse(
					responseCode = "400",
					description = "Złe obecne hasło, za słabe lub niezmienione nowe hasło, brak pola (fieldErrors) "
							+ "albo nieczytelny JSON",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły albo konto już nie istnieje",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<Void> changePassword(@AuthenticationPrincipal UserPrincipal principal,
			@Valid @RequestBody ChangePasswordCommand command) {
		changePasswordUseCase.execute(principal.id(), command);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/preferences")
	@Operation(
			summary = "Odczyt preferencji",
			description = "Zwraca preferencje zalogowanego użytkownika: alerty budżetowe, podpowiedzi AI, tygodniowe "
					+ "podsumowanie e-mail i motyw (LIGHT, DARK, SYSTEM). Nowe konto ma alerty i podpowiedzi włączone, "
					+ "podsumowanie wyłączone i motyw LIGHT. Konto wskazuje wyłącznie token JWT.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Preferencje użytkownika",
					content = @Content(schema = @Schema(implementation = PreferencesResponse.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły albo konto już nie istnieje",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<PreferencesResponse> getPreferences(@AuthenticationPrincipal UserPrincipal principal) {
		return ResponseEntity.ok(getPreferencesUseCase.execute(principal.id()));
	}

	@PutMapping("/preferences")
	@Operation(
			summary = "Aktualizacja preferencji",
			description = "Zastępuje wszystkie cztery preferencje zalogowanego użytkownika (wszystkie pola są "
					+ "wymagane). Konto wskazuje wyłącznie token JWT, a dodatkowe pola w żądaniu są ignorowane. "
					+ "Zmiana nie wpływa na zapisane transakcje.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Preferencje po zmianie",
					content = @Content(schema = @Schema(implementation = PreferencesResponse.class))),
			@ApiResponse(
					responseCode = "400",
					description = "Brak pola (fieldErrors) albo nieznany motyw lub nieczytelny JSON",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły albo konto już nie istnieje",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<PreferencesResponse> updatePreferences(@AuthenticationPrincipal UserPrincipal principal,
			@Valid @RequestBody UpdatePreferencesCommand command) {
		return ResponseEntity.ok(updatePreferencesUseCase.execute(principal.id(), command));
	}

}
