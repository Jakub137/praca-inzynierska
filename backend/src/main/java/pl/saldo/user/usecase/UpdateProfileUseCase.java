package pl.saldo.user.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.user.api.UserResponse;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@Service
public class UpdateProfileUseCase {

	// Internal message only: the client sees the generic Polish 401 text from GlobalExceptionHandler.
	private static final String USER_NOT_FOUND = "Authenticated user no longer exists";

	private final UserRepository userRepository;
	private final Clock clock;

	public UpdateProfileUseCase(UserRepository userRepository, Clock clock) {
		this.userRepository = userRepository;
		this.clock = clock;
	}

	// userId comes only from the token. No explicit save: the entity is managed, so changes are flushed on commit.
	@Transactional
	public UserResponse execute(UUID userId, UpdateProfileCommand command) {
		UserEntity user = userRepository.findForUpdateById(userId)
				.orElseThrow(() -> new InsufficientAuthenticationException(USER_NOT_FOUND));
		user.updateProfile(command.firstName(), command.lastName(), command.defaultCurrency(), Instant.now(clock));
		return UserResponse.fromEntity(user);
	}

}
