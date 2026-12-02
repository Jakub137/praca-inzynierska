package pl.saldo.user.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.shared.error.ApiFieldError;
import pl.saldo.user.domain.InvalidPasswordChangeException;
import pl.saldo.user.domain.UserEntity;

@Service
public class ChangePasswordUseCase {

	private static final ApiFieldError WRONG_CURRENT_PASSWORD =
			new ApiFieldError("currentPassword", "Obecne hasło jest nieprawidłowe");
	private static final ApiFieldError UNCHANGED_PASSWORD =
			new ApiFieldError("newPassword", "Nowe hasło musi różnić się od obecnego");

	private final CurrentUserFinder currentUserFinder;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public ChangePasswordUseCase(CurrentUserFinder currentUserFinder, PasswordEncoder passwordEncoder, Clock clock) {
		this.currentUserFinder = currentUserFinder;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	// The row lock is held while BCrypt runs (matches and encode), so the current password is checked against a hash
	// that cannot change before commit. Plain reads, such as the one in the JWT filter, are not blocked.
	// No explicit save: the entity is managed, so changes are flushed on commit.
	@Transactional
	public void execute(UUID userId, ChangePasswordCommand command) {
		UserEntity user = currentUserFinder.findForUpdate(userId);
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
