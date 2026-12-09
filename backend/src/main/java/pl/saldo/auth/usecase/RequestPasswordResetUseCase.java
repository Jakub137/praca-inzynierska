package pl.saldo.auth.usecase;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import pl.saldo.auth.infrastructure.PasswordResetEmailSender;

@Service
public class RequestPasswordResetUseCase {

	private static final Logger log = LoggerFactory.getLogger(RequestPasswordResetUseCase.class);

	private final IssuePasswordResetTokenUseCase issuePasswordResetToken;
	private final PasswordResetEmailSender emailSender;

	public RequestPasswordResetUseCase(
			IssuePasswordResetTokenUseCase issuePasswordResetToken, PasswordResetEmailSender emailSender) {
		this.issuePasswordResetToken = issuePasswordResetToken;
		this.emailSender = emailSender;
	}

	// Runs on the application task executor after the controller has already answered 202. The same path is taken
	// whether the account exists or not, so the response time cannot reveal it. Not transactional on purpose: the
	// database work is in IssuePasswordResetTokenUseCase (another bean, so its proxy applies), and the e-mail is sent
	// after that transaction has committed.
	@Async
	public void execute(RequestPasswordResetCommand command) {
		issueToken(command).ifPresent(this::sendEmail);
	}

	private Optional<PasswordResetNotice> issueToken(RequestPasswordResetCommand command) {
		try {
			return issuePasswordResetToken.execute(command.email());
		}
		catch (RuntimeException exception) {
			// Only the exception type: the message can contain the address.
			log.error("Password reset token was not issued: {}", exception.getClass().getSimpleName());
			return Optional.empty();
		}
	}

	private void sendEmail(PasswordResetNotice notice) {
		try {
			emailSender.send(notice);
		}
		catch (RuntimeException exception) {
			// Only the id and the exception type: mail exceptions can carry the recipient's address.
			log.error("Password reset e-mail failed for user {}: {}", notice.userId(), exception.getClass().getSimpleName());
		}
	}

}
