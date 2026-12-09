package pl.saldo.auth.infrastructure;

import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import pl.saldo.auth.usecase.PasswordResetNotice;
import pl.saldo.shared.mail.HtmlEmailSender;

@Component
public class PasswordResetEmailSender {

	private static final String TEMPLATE = "email/password-reset";
	private static final String SUBJECT = "Saldo: reset hasła";
	private static final String RESET_PATH = "/reset-password";
	private static final String TOKEN_PARAMETER = "token";

	private final HtmlEmailSender emailSender;
	private final PasswordResetProperties properties;

	public PasswordResetEmailSender(HtmlEmailSender emailSender, PasswordResetProperties properties) {
		this.emailSender = emailSender;
		this.properties = properties;
	}

	public void send(PasswordResetNotice notice) {
		emailSender.send(notice.email(), SUBJECT, TEMPLATE, Map.of(
				"firstName", notice.firstName(),
				"resetLink", resetLink(notice.token()),
				"validityMinutes", properties.tokenTtl().toMinutes()));
	}

	// The token is URL-safe Base64, so it needs no encoding.
	private String resetLink(String token) {
		return UriComponentsBuilder.fromUriString(properties.frontendUrl())
				.path(RESET_PATH)
				.queryParam(TOKEN_PARAMETER, token)
				.build()
				.toUriString();
	}

}
