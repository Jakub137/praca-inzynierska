package pl.saldo.user.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.user.api.PreferencesResponse;

@Service
public class GetPreferencesUseCase {

	private final CurrentUserFinder currentUserFinder;

	public GetPreferencesUseCase(CurrentUserFinder currentUserFinder) {
		this.currentUserFinder = currentUserFinder;
	}

	// Plain read: no row lock, so a read never waits for a password change or a profile update.
	@Transactional(readOnly = true)
	public PreferencesResponse execute(UUID userId) {
		return PreferencesResponse.fromEntity(currentUserFinder.find(userId));
	}

}
