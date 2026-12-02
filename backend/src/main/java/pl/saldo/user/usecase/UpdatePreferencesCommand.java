package pl.saldo.user.usecase;

import jakarta.validation.constraints.NotNull;
import pl.saldo.user.domain.Theme;

// Boolean wrappers on purpose: a missing field must be a validation error, not a silent false.
public record UpdatePreferencesCommand(
		@NotNull(message = "Ustawienie alertów budżetowych jest wymagane")
		Boolean budgetAlertsEnabled,

		@NotNull(message = "Ustawienie podpowiedzi AI jest wymagane")
		Boolean aiSuggestionsEnabled,

		@NotNull(message = "Ustawienie tygodniowego podsumowania e-mail jest wymagane")
		Boolean weeklyEmailDigestEnabled,

		@NotNull(message = "Motyw jest wymagany")
		Theme theme) {
}
