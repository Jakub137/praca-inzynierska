package pl.saldo.user.usecase;

import java.util.UUID;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Component;

import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@Component
public class CurrentUserFinder {

	// Internal message only: the client sees the generic Polish 401 text from GlobalExceptionHandler.
	private static final String USER_NOT_FOUND = "Authenticated user no longer exists";

	private final UserRepository userRepository;

	public CurrentUserFinder(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	// Plain read, no lock. A token whose account was deleted is reported as 401, never 404.
	public UserEntity find(UUID userId) {
		return userRepository.findById(userId).orElseThrow(CurrentUserFinder::userNotFound);
	}

	// Takes the row lock, so it must be called inside a transaction; use it for every change of a user.
	public UserEntity findForUpdate(UUID userId) {
		return userRepository.findForUpdateById(userId).orElseThrow(CurrentUserFinder::userNotFound);
	}

	private static InsufficientAuthenticationException userNotFound() {
		return new InsufficientAuthenticationException(USER_NOT_FOUND);
	}

}
