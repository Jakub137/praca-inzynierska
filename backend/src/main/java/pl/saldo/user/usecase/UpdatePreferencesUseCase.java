package pl.saldo.user.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.user.api.PreferencesResponse;
import pl.saldo.user.domain.UserEntity;

@Service
public class UpdatePreferencesUseCase {

	private final CurrentUserFinder currentUserFinder;
	private final Clock clock;

	public UpdatePreferencesUseCase(CurrentUserFinder currentUserFinder, Clock clock) {
		this.currentUserFinder = currentUserFinder;
		this.clock = clock;
	}

	// userId comes only from the token. No explicit save: the entity is managed, so changes are flushed on commit.
	@Transactional
	public PreferencesResponse execute(UUID userId, UpdatePreferencesCommand command) {
		UserEntity user = currentUserFinder.findForUpdate(userId);
		user.updatePreferences(
				command.budgetAlertsEnabled(),
				command.aiSuggestionsEnabled(),
				command.weeklyEmailDigestEnabled(),
				command.theme(),
				Instant.now(clock));
		return PreferencesResponse.fromEntity(user);
	}

}
