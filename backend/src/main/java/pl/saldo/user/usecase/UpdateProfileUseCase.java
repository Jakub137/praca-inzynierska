package pl.saldo.user.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.user.api.UserResponse;
import pl.saldo.user.domain.UserEntity;

@Service
public class UpdateProfileUseCase {

	private final CurrentUserFinder currentUserFinder;
	private final Clock clock;

	public UpdateProfileUseCase(CurrentUserFinder currentUserFinder, Clock clock) {
		this.currentUserFinder = currentUserFinder;
		this.clock = clock;
	}

	// userId comes only from the token. No explicit save: the entity is managed, so changes are flushed on commit.
	@Transactional
	public UserResponse execute(UUID userId, UpdateProfileCommand command) {
		UserEntity user = currentUserFinder.findForUpdate(userId);
		user.updateProfile(command.firstName(), command.lastName(), command.defaultCurrency(), Instant.now(clock));
		return UserResponse.fromEntity(user);
	}

}
