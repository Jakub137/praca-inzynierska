package pl.saldo.auth.usecase;

import java.time.Clock;
import java.time.Instant;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.auth.domain.InvalidPasswordResetTokenException;
import pl.saldo.auth.domain.PasswordResetTokens;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@Service
public class ConfirmPasswordResetUseCase {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public ConfirmPasswordResetUseCase(UserRepository userRepository, PasswordEncoder passwordEncoder, Clock clock) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	// The row lock is taken by the query that finds the token owner and held while BCrypt runs, as in
	// ChangePasswordUseCase. CurrentUserFinder is not used on purpose: it reports a missing account as 401, and this
	// public endpoint must answer 400 (the account is named by the token, not by a session).
	// No explicit save: the entity is managed, so changes are flushed on commit.
	@Transactional
	public void execute(ConfirmPasswordResetCommand command) {
		String tokenHash = PasswordResetTokens.hash(command.token());
		Instant now = Instant.now(clock);
		UserEntity user = userRepository.findForUpdateByPasswordResetTokenHash(tokenHash)
				.filter(candidate -> candidate.hasValidPasswordResetToken(tokenHash, now))
				.orElseThrow(InvalidPasswordResetTokenException::new);
		user.completePasswordReset(passwordEncoder.encode(command.newPassword()), now);
	}

}
