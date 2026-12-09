package pl.saldo.auth.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.auth.domain.PasswordResetTokens;
import pl.saldo.auth.infrastructure.PasswordResetProperties;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@Service
public class IssuePasswordResetTokenUseCase {

	private final UserRepository userRepository;
	private final PasswordResetProperties properties;
	private final Clock clock;

	public IssuePasswordResetTokenUseCase(UserRepository userRepository, PasswordResetProperties properties, Clock clock) {
		this.userRepository = userRepository;
		this.properties = properties;
		this.clock = clock;
	}

	// The transaction covers only the database work. The caller sends the e-mail after the commit, outside it.
	// Empty result = no account with this address. No explicit save: the entity is managed, so it is flushed on commit.
	@Transactional
	public Optional<PasswordResetNotice> execute(String email) {
		return userRepository.findForUpdateByEmailIgnoreCase(email).map(this::issueFor);
	}

	private PasswordResetNotice issueFor(UserEntity user) {
		String token = PasswordResetTokens.newToken();
		Instant now = Instant.now(clock);
		user.startPasswordReset(PasswordResetTokens.hash(token), now.plus(properties.tokenTtl()), now);
		return new PasswordResetNotice(user.getId(), user.getEmail(), user.getFirstName(), token);
	}

}
