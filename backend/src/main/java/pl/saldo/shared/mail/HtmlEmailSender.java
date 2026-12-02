package pl.saldo.shared.mail;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Component
public class HtmlEmailSender {

	private static final Locale LOCALE = Locale.forLanguageTag("pl-PL");

	private final JavaMailSender mailSender;
	private final TemplateEngine templateEngine;
	private final AppMailProperties properties;

	public HtmlEmailSender(JavaMailSender mailSender, TemplateEngine templateEngine, AppMailProperties properties) {
		this.mailSender = mailSender;
		this.templateEngine = templateEngine;
		this.properties = properties;
	}

	// templateName is relative to src/main/resources/templates, without the .html suffix (e.g. "email/weekly-digest").
	public void send(String to, String subject, String templateName, Map<String, Object> variables) {
		String html = templateEngine.process(templateName, new Context(LOCALE, variables));
		mailSender.send(buildMessage(to, subject, html));
	}

	private MimeMessage buildMessage(String to, String subject, String html) {
		MimeMessage message = mailSender.createMimeMessage();
		try {
			MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
			helper.setFrom(properties.from());
			helper.setTo(to);
			helper.setSubject(subject);
			helper.setText(html, true);
		}
		catch (MessagingException exception) {
			throw new MailPreparationException("Could not prepare the e-mail message", exception);
		}
		return message;
	}

}
