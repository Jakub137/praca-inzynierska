package pl.saldo.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.then;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pl.saldo.auth.usecase.PasswordResetNotice;
import pl.saldo.shared.mail.HtmlEmailSender;

@ExtendWith(MockitoExtension.class)
class PasswordResetEmailSenderTest {

	private static final PasswordResetNotice NOTICE =
			new PasswordResetNotice(UUID.randomUUID(), "jan@example.com", "Jan", "abc");

	@Mock
	private HtmlEmailSender htmlEmailSender;

	@Captor
	private ArgumentCaptor<Map<String, Object>> variables;

	@Test
	void shouldSendPolishSubjectAndTemplateToTheAccountAddress() {
		sender("http://localhost:3000").send(NOTICE);

		then(htmlEmailSender).should().send(
				eq("jan@example.com"), eq("Saldo: reset hasła"), eq("email/password-reset"), variables.capture());
		assertThat(variables.getValue()).containsEntry("firstName", "Jan").containsEntry("validityMinutes", 30L);
	}

	@Test
	void shouldBuildLinkFromConfiguredFrontendAddress() {
		sender("http://localhost:3000").send(NOTICE);

		then(htmlEmailSender).should().send(eq("jan@example.com"), eq("Saldo: reset hasła"),
				eq("email/password-reset"), variables.capture());
		assertThat(variables.getValue())
				.containsEntry("resetLink", "http://localhost:3000/reset-password?token=abc");
	}

	@Test
	void shouldNotDoubleTheSlashWhenFrontendAddressEndsWithSlash() {
		sender("https://saldo.example/").send(NOTICE);

		then(htmlEmailSender).should().send(eq("jan@example.com"), eq("Saldo: reset hasła"),
				eq("email/password-reset"), variables.capture());
		assertThat(variables.getValue())
				.containsEntry("resetLink", "https://saldo.example/reset-password?token=abc");
	}

	private PasswordResetEmailSender sender(String frontendUrl) {
		return new PasswordResetEmailSender(htmlEmailSender,
				new PasswordResetProperties(frontendUrl, Duration.ofMinutes(30)));
	}

}
