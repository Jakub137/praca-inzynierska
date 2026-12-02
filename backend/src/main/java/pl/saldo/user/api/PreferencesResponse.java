package pl.saldo.user.api;

import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;

public record PreferencesResponse(
		boolean budgetAlertsEnabled,
		boolean aiSuggestionsEnabled,
		boolean weeklyEmailDigestEnabled,
		Theme theme) {

	public static PreferencesResponse fromEntity(UserEntity user) {
		return new PreferencesResponse(
				user.isBudgetAlertsEnabled(),
				user.isAiSuggestionsEnabled(),
				user.isWeeklyEmailDigestEnabled(),
				user.getTheme());
	}

}
