package pl.saldo.notification.api;

import java.util.List;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import pl.saldo.notification.usecase.GetNotificationsUseCase;
import pl.saldo.shared.security.UserPrincipal;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "Powiadomienia zalogowanego użytkownika")
public class NotificationController {

	private final GetNotificationsUseCase getNotificationsUseCase;

	public NotificationController(GetNotificationsUseCase getNotificationsUseCase) {
		this.getNotificationsUseCase = getNotificationsUseCase;
	}

	@GetMapping
	@Operation(
			summary = "Lista powiadomień",
			description = "Powiadomienia liczone w chwili zapytania: limity bieżącego miesiąca ze statusem WARNING "
					+ "lub EXCEEDED (pomijane, gdy użytkownik wyłączył alerty budżetowe) oraz płatności cykliczne "
					+ "zaległe i z terminem w ciągu 7 dni. Kolejność: płatności po terminie, limity przekroczone, "
					+ "nadchodzące płatności, ostrzeżenia o limitach.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Lista powiadomień (pusta, gdy nie ma o czym przypominać)",
					content = @Content(array = @ArraySchema(schema = @Schema(implementation = NotificationResponse.class)))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<List<NotificationResponse>> getNotifications(
			@AuthenticationPrincipal UserPrincipal principal) {
		return ResponseEntity.ok(getNotificationsUseCase.execute(principal.id()));
	}

}
