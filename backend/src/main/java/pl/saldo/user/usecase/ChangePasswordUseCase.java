package pl.saldo.user.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.shared.error.ApiFieldError;
import pl.saldo.user.domain.InvalidPasswordChangeException;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@Service
public class ChangePasswordUseCase {

	// Internal message only: the client sees the generic Polish 401 text from GlobalExceptionHandler.
	private static final String USER_NOT_FOUND = "Authenticated user no longer exists";

	private static final ApiFieldError WRONG_CURRENT_PASSWORD =
			new ApiFieldError("currentPassword", "Obecne hasło jest nieprawidłowe");
	private static final ApiFieldError UNCHANGED_PASSWORD =
			new ApiFieldError("newPassword", "Nowe hasło musi różnić się od obecnego");

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public ChangePasswordUseCase(UserRepository userRepository, PasswordEncoder passwordEncoder, Clock clock) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	// The row lock is held while BCrypt runs (matches and encode), so the current password is checked against a hash
	// that cannot change before commit. Plain reads, such as the one in the JWT filter, are not blocked.
	// No explicit save: the entity is managed, so changes are flushed on commit.
	@Transactional
	public void execute(UUID userId, ChangePasswordCommand command) {
		UserEntity user = userRepository.findForUpdateById(userId)
				.orElseThrow(() -> new InsufficientAuthenticationException(USER_NOT_FOUND));
		requireCurrentPassword(command, user);
		requireDifferentPassword(command);
		user.changePassword(passwordEncoder.encode(command.newPassword()), Instant.now(clock));
	}

	private void requireCurrentPassword(ChangePasswordCommand command, UserEntity user) {
		if (!passwordEncoder.matches(command.currentPassword(), user.getPasswordHash())) {
			throw new InvalidPasswordChangeException(List.of(WRONG_CURRENT_PASSWORD));
		}
	}

	// Must run after requireCurrentPassword: only then is currentPassword known to be the stored one, so a plain
	// string comparison gives the same answer as a second, slow BCrypt check.
	private void requireDifferentPassword(ChangePasswordCommand command) {
		if (command.newPassword().equals(command.currentPassword())) {
			throw new InvalidPasswordChangeException(List.of(UNCHANGED_PASSWORD));
		}
	}

}
