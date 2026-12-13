package pl.saldo.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.auth.domain.InvalidPasswordResetTokenException;
import pl.saldo.auth.domain.PasswordResetTokens;
import pl.saldo.auth.infrastructure.PasswordResetProperties;
import pl.saldo.auth.usecase.RequestPasswordResetUseCase;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.security.JwtService;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

// No @Transactional: the request is handled on a background thread, which cannot see uncommitted rows.
// Rows are committed by the test and removed in @AfterEach.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PasswordResetIntegrationTest {

	private static final String REQUEST_URI = "/api/v1/auth/password-reset/request";
	private static final String CONFIRM_URI = "/api/v1/auth/password-reset/confirm";
	private static final String LOGIN_URI = "/api/v1/auth/login";
	private static final String ME_URI = "/api/v1/auth/me";
	private static final String OLD_PASSWORD = "Stare!Haslo1";
	private static final String NEW_PASSWORD = "Nowe!Haslo2";
	private static final long MAIL_TIMEOUT_MS = 5000;
	private static final long NO_MAIL_WAIT_MS = 1000;
	private static final Pattern TOKEN_IN_LINK = Pattern.compile("token=([A-Za-z0-9_-]{43})");

	// The mail server is a mock: the real JavaMailSender would try to connect to SMTP.
	@MockitoBean
	private JavaMailSender mailSender;

	private final MockMvcTester mvc;
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final Clock clock;
	private final PasswordResetProperties properties;
	private final RequestPasswordResetUseCase requestPasswordResetUseCase;
	private final ApplicationContext context;
	private final List<UUID> createdUserIds = new ArrayList<>();

	@Autowired
	PasswordResetIntegrationTest(MockMvcTester mvc, UserRepository userRepository, PasswordEncoder passwordEncoder,
			JwtService jwtService, Clock clock, PasswordResetProperties properties,
			RequestPasswordResetUseCase requestPasswordResetUseCase, ApplicationContext context) {
		this.mvc = mvc;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.clock = clock;
		this.properties = properties;
		this.requestPasswordResetUseCase = requestPasswordResetUseCase;
		this.context = context;
	}

	@BeforeEach
	void setUp() {
		given(mailSender.createMimeMessage()).willAnswer(invocation -> new MimeMessage((Session) null));
	}

	@AfterEach
	void tearDown() {
		userRepository.deleteAllById(createdUserIds);
	}

	@Test
	void shouldReturnIdenticalResponseForExistingAndUnknownEmail() {
		UserEntity user = saveUser();

		MvcTestResult existing = requestReset(user.getEmail());
		MvcTestResult unknown = requestReset(uniqueEmail());

		assertThat(existing).hasStatus(HttpStatus.ACCEPTED);
		assertThat(unknown).hasStatus(HttpStatus.ACCEPTED);
		assertThat(existing).bodyJson().extractingPath("$.message")
				.isEqualTo(PasswordResetRequestResponse.ACCEPTED_MESSAGE);
		assertThat(responseBody(existing)).isEqualTo(responseBody(unknown));
		// Waits for the background e-mail of the existing account, so it cannot reach the mock during the next test.
		verify(mailSender, timeout(MAIL_TIMEOUT_MS)).send(any(MimeMessage.class));
	}

	@Test
	void shouldSendPolishEmailWithWorkingLinkAndLetUserSetNewPassword() throws Exception {
		UserEntity user = saveUser();

		assertThat(requestReset(user.getEmail())).hasStatus(HttpStatus.ACCEPTED);

		MimeMessage message = awaitSentMessage();
		assertThat(message.getAllRecipients()).hasSize(1);
		assertThat(message.getAllRecipients()[0].toString()).isEqualTo(user.getEmail());
		assertThat(message.getSubject()).isEqualTo("Saldo: reset hasła");
		String html = (String) message.getContent();
		assertThat(html).contains("Reset hasła", "Cześć", "Jan", "Ustaw nowe hasło", "30", "zignoruj tę wiadomość",
				properties.frontendUrl() + "/reset-password?token=");
		
		String token = tokenFrom(html);
		UserEntity afterRequest = reload(user);
		assertThat(afterRequest.getPasswordResetTokenHash()).isEqualTo(PasswordResetTokens.hash(token));
		assertThat(afterRequest.getPasswordResetTokenHash()).isNotEqualTo(token);
		assertThat(Duration.between(Instant.now(clock), afterRequest.getPasswordResetExpiresAt()))
				.isBetween(Duration.ofMinutes(29), Duration.ofMinutes(30));
		// Brevo (free plan) rewrites <a href> links for click tracking, so the one-time link stays plain text.
		assertThat(html).contains("Skopiuj adres do przeglądarki, jeśli nie jest klikalny")
				.doesNotContain("<a ", "href=");
		MvcTestResult confirm = confirmReset(token, NEW_PASSWORD);

		assertThat(confirm).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(confirm).bodyText().isEmpty();
		UserEntity afterConfirm = reload(user);
		assertThat(afterConfirm.getPasswordResetTokenHash()).isNull();
		assertThat(afterConfirm.getPasswordResetExpiresAt()).isNull();
		assertThat(login(user.getEmail(), NEW_PASSWORD)).hasStatus(HttpStatus.OK);
		assertThat(login(user.getEmail(), OLD_PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldNotSendEmailForUnknownAddress() {
		MvcTestResult result = requestReset(uniqueEmail());

		assertThat(result).hasStatus(HttpStatus.ACCEPTED);
		verify(mailSender, after(NO_MAIL_WAIT_MS).never()).send(any(MimeMessage.class));
	}

	@Test
	void shouldSendEmailForAddressWithOtherLetterCaseAndSurroundingSpaces() throws Exception {
		UserEntity user = saveUser();

		MvcTestResult result = requestReset("  " + user.getEmail().toUpperCase() + "  ");

		assertThat(result).hasStatus(HttpStatus.ACCEPTED);
		MimeMessage message = awaitSentMessage();
		assertThat(message.getAllRecipients()[0].toString()).isEqualTo(user.getEmail());
	}

	@Test
	void shouldReturn202AndKeepTokenWhenSmtpFails() {
		UserEntity user = saveUser();
		willThrow(new MailSendException("smtp down")).given(mailSender).send(any(MimeMessage.class));

		MvcTestResult result = requestReset(user.getEmail());

		assertThat(result).hasStatus(HttpStatus.ACCEPTED);
		verify(mailSender, timeout(MAIL_TIMEOUT_MS)).send(any(MimeMessage.class));
		assertThat(reload(user).getPasswordResetTokenHash()).isNotNull();
	}

	@Test
	void shouldRejectExpiredTokenAndKeepPassword() {
		UserEntity user = saveUser();
		String token = startReset(user, Instant.now(clock).minusSeconds(1));

		MvcTestResult result = confirmReset(token, NEW_PASSWORD);

		assertTokenRejected(result);
		assertThat(login(user.getEmail(), OLD_PASSWORD)).hasStatus(HttpStatus.OK);
		assertThat(login(user.getEmail(), NEW_PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldRejectSecondUseOfTheSameToken() {
		UserEntity user = saveUser();
		String token = startReset(user, Instant.now(clock).plus(Duration.ofMinutes(30)));
		assertThat(confirmReset(token, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

		MvcTestResult second = confirmReset(token, "Inne!Haslo3");

		assertTokenRejected(second);
		assertThat(login(user.getEmail(), NEW_PASSWORD)).hasStatus(HttpStatus.OK);
		assertThat(login(user.getEmail(), "Inne!Haslo3")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldRejectUnknownToken() {
		saveUser();

		assertTokenRejected(confirmReset(PasswordResetTokens.newToken(), NEW_PASSWORD));
	}

	@Test
	void shouldKeepTokenUsableAfterWeakPasswordIsRejected() {
		UserEntity user = saveUser();
		String token = startReset(user, Instant.now(clock).plus(Duration.ofMinutes(30)));

		MvcTestResult weak = confirmReset(token, "abc");

		assertThat(weak).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(weak).bodyJson().extractingPath("$.fieldErrors[*].field").asArray().containsOnly("newPassword");
		assertThat(reload(user).getPasswordResetTokenHash()).isNotNull();
		assertThat(confirmReset(token, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	void shouldReturn400NotUnauthorizedWhenAccountWasDeletedAfterTheLinkWasSent() {
		UserEntity user = saveUser();
		String token = startReset(user, Instant.now(clock).plus(Duration.ofMinutes(30)));
		userRepository.deleteById(user.getId());

		assertTokenRejected(confirmReset(token, NEW_PASSWORD));
	}

	// Accepted limitation of stateless JWT (ADR-005): a token issued before the reset works until it expires.
	@Test
	void shouldKeepEarlierJwtValidAfterReset() {
		UserEntity user = saveUser();
		String jwt = jwtService.generateToken(user);
		String token = startReset(user, Instant.now(clock).plus(Duration.ofMinutes(30)));
		assertThat(confirmReset(token, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

		MvcTestResult me = mvc.get().uri(ME_URI).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt).exchange();

		assertThat(me).hasStatus(HttpStatus.OK);
	}

	@Test
	void shouldRunUseCaseThroughAsyncProxyAndKeepApplicationTaskExecutor() {
		assertThat(AopUtils.isAopProxy(requestPasswordResetUseCase)).isTrue();
		assertThat(context.containsBean("applicationTaskExecutor")).isTrue();
	}

	private void assertTokenRejected(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("token");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].message")
				.isEqualTo(InvalidPasswordResetTokenException.MESSAGE);
	}

	// Stores a reset the way the use case does, so a test can use the plain token without reading an e-mail.
	private String startReset(UserEntity user, Instant expiresAt) {
		String token = PasswordResetTokens.newToken();
		UserEntity stored = reload(user);
		stored.startPasswordReset(PasswordResetTokens.hash(token), expiresAt, Instant.now(clock));
		userRepository.saveAndFlush(stored);
		return token;
	}

	private UserEntity saveUser() {
		UserEntity user = userRepository.saveAndFlush(new UserEntity(
				uniqueEmail(), passwordEncoder.encode(OLD_PASSWORD), "Jan", "Kowalski", SupportedCurrency.PLN,
				Instant.now(clock).minus(Duration.ofDays(1))));
		createdUserIds.add(user.getId());
		return user;
	}

	private UserEntity reload(UserEntity user) {
		return userRepository.findById(user.getId()).orElseThrow();
	}

	private static String uniqueEmail() {
		return "reset-" + UUID.randomUUID() + "@example.com";
	}

	private MimeMessage awaitSentMessage() {
		ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
		verify(mailSender, timeout(MAIL_TIMEOUT_MS)).send(sent.capture());
		return sent.getValue();
	}

	private static String tokenFrom(String html) {
		Matcher matcher = TOKEN_IN_LINK.matcher(html);
		assertThat(matcher.find()).isTrue();
		return matcher.group(1);
	}

	private MvcTestResult requestReset(String email) {
		return mvc.post().uri(REQUEST_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"%s"}""".formatted(email))
				.exchange();
	}

	private MvcTestResult confirmReset(String token, String newPassword) {
		return mvc.post().uri(CONFIRM_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"token":"%s","newPassword":"%s"}""".formatted(token, newPassword))
				.exchange();
	}

	private MvcTestResult login(String email, String password) {
		return mvc.post().uri(LOGIN_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"%s","password":"%s"}""".formatted(email, password))
				.exchange();
	}

	private static String responseBody(MvcTestResult result) {
		try {
			return result.getResponse().getContentAsString();
		}
		catch (java.io.UnsupportedEncodingException exception) {
			throw new IllegalStateException(exception);
		}
	}

}
