package pl.saldo.auth.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mail.MailSendException;
import org.springframework.scheduling.annotation.Async;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import pl.saldo.auth.infrastructure.PasswordResetEmailSender;

@ExtendWith(MockitoExtension.class)
class RequestPasswordResetUseCaseTest {

	private static final String EMAIL = "jan@example.com";
	private static final UUID USER_ID = UUID.randomUUID();
	private static final PasswordResetNotice NOTICE = new PasswordResetNotice(USER_ID, EMAIL, "Jan", "secret-token");
	private static final RequestPasswordResetCommand COMMAND = new RequestPasswordResetCommand(EMAIL);

	@Mock
	private IssuePasswordResetTokenUseCase issuePasswordResetToken;

	@Mock
	private PasswordResetEmailSender emailSender;

	private final Logger useCaseLogger = (Logger) LoggerFactory.getLogger(RequestPasswordResetUseCase.class);
	private final ListAppender<ILoggingEvent> logAppender = new ListAppender<>();
	private RequestPasswordResetUseCase useCase;

	@BeforeEach
	void setUp() {
		useCase = new RequestPasswordResetUseCase(issuePasswordResetToken, emailSender);
		logAppender.start();
		useCaseLogger.addAppender(logAppender);
	}

	@AfterEach
	void tearDown() {
		useCaseLogger.detachAppender(logAppender);
	}

	@Test
	void shouldSendEmailWhenTokenWasIssued() {
		given(issuePasswordResetToken.execute(EMAIL)).willReturn(Optional.of(NOTICE));

		useCase.execute(COMMAND);

		then(emailSender).should().send(NOTICE);
	}

	@Test
	void shouldSendNothingWhenNoAccountHasThisAddress() {
		given(issuePasswordResetToken.execute(EMAIL)).willReturn(Optional.empty());

		useCase.execute(COMMAND);

		then(emailSender).shouldHaveNoInteractions();
	}

	@Test
	void shouldSwallowMailFailureAndLogOnlyUserIdAndExceptionType() {
		given(issuePasswordResetToken.execute(EMAIL)).willReturn(Optional.of(NOTICE));
		willThrow(new MailSendException("refused for " + EMAIL + " with secret-token")).given(emailSender).send(NOTICE);

		assertThatCode(() -> useCase.execute(COMMAND)).doesNotThrowAnyException();

		assertThat(logAppender.list).singleElement().satisfies(event -> {
			assertThat(event.getFormattedMessage())
					.contains(USER_ID.toString(), "MailSendException")
					.doesNotContain(EMAIL, "secret-token", "refused");
			assertThat(event.getThrowableProxy()).isNull();
		});
	}

	@Test
	void shouldSwallowFailureToIssueTokenAndSendNothing() {
		given(issuePasswordResetToken.execute(EMAIL))
				.willThrow(new DataAccessResourceFailureException("database down for " + EMAIL));

		assertThatCode(() -> useCase.execute(COMMAND)).doesNotThrowAnyException();

		then(emailSender).shouldHaveNoInteractions();
		assertThat(logAppender.list).singleElement().satisfies(event -> {
			assertThat(event.getFormattedMessage())
					.contains("DataAccessResourceFailureException")
					.doesNotContain(EMAIL, "database down");
			assertThat(event.getThrowableProxy()).isNull();
		});
	}

	@Test
	void shouldBeAnnotatedToRunInTheBackground() throws NoSuchMethodException {
		assertThat(RequestPasswordResetUseCase.class.getMethod("execute", RequestPasswordResetCommand.class)
				.isAnnotationPresent(Async.class)).isTrue();
	}

}
