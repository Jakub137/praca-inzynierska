package pl.saldo.user.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import pl.saldo.TestcontainersConfiguration;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.security.JwtService;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChangePasswordIntegrationTest {

	private static final String PASSWORD_URI = "/api/v1/users/password";
	private static final String LOGIN_URI = "/api/v1/auth/login";
	private static final String ME_URI = "/api/v1/auth/me";
	private static final String OWNER_EMAIL = "haslo.wlasciciel@example.com";
	private static final String OTHER_EMAIL = "haslo.inny@example.com";
	private static final String CURRENT = "Stare!Haslo1";
	private static final String NEW = "Nowe!Haslo2";

	private final MockMvcTester mvc;
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final Clock clock;
	private final EntityManager entityManager;

	@Autowired
	ChangePasswordIntegrationTest(MockMvcTester mvc, UserRepository userRepository, PasswordEncoder passwordEncoder,
			JwtService jwtService, Clock clock, EntityManager entityManager) {
		this.mvc = mvc;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.clock = clock;
		this.entityManager = entityManager;
	}

	@Test
	void shouldStoreNewBcryptHashAndAllowLoginOnlyWithNewPassword() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		String token = jwtService.generateToken(owner);

		MvcTestResult result = changePassword(token, body(CURRENT, NEW));

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(result).bodyText().isEmpty();
		UserEntity stored = reload(owner);
		assertThat(stored.getPasswordHash()).startsWith("$2a$12$");
		assertThat(passwordEncoder.matches(NEW, stored.getPasswordHash())).isTrue();
		assertThat(passwordEncoder.matches(CURRENT, stored.getPasswordHash())).isFalse();
		assertThat(stored.getUpdatedAt()).isAfter(stored.getCreatedAt());
		assertThat(login(OWNER_EMAIL, NEW)).hasStatus(HttpStatus.OK);
		// Accepted limitation of stateless JWT (ADR-005): a token issued before the change works until it expires.
		assertThat(mvc.get().uri(ME_URI).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange())
				.hasStatus(HttpStatus.OK);
		assertThat(login(OWNER_EMAIL, CURRENT)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldReturn400AndKeepHashWhenCurrentPasswordIsWrong() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		String originalHash = owner.getPasswordHash();

		MvcTestResult result = changePassword(jwtService.generateToken(owner), body("Zle!Haslo99", NEW));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("currentPassword");
		assertThat(reload(owner).getPasswordHash()).isEqualTo(originalHash);
	}

	@Test
	void shouldReturn400AndKeepHashWhenNewPasswordIsTooWeak() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		String originalHash = owner.getPasswordHash();

		MvcTestResult result = changePassword(jwtService.generateToken(owner), body(CURRENT, "slabe"));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("newPassword");
		assertThat(reload(owner).getPasswordHash()).isEqualTo(originalHash);
	}

	@Test
	void shouldChangeOnlyTokenOwnerEvenWhenBodyNamesAnotherUser() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		UserEntity other = saveUser(OTHER_EMAIL);
		String otherHash = other.getPasswordHash();

		MvcTestResult result = changePassword(jwtService.generateToken(owner), """
				{"userId": "%s", "email": "%s", "currentPassword": "%s", "newPassword": "%s"}"""
				.formatted(other.getId(), OTHER_EMAIL, CURRENT, NEW));

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(passwordEncoder.matches(NEW, reload(owner).getPasswordHash())).isTrue();
		assertThat(reload(other).getPasswordHash()).isEqualTo(otherHash);
	}

	@Test
	void shouldReturn401WithoutTokenAndKeepHash() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		String originalHash = owner.getPasswordHash();

		MvcTestResult result = mvc.put().uri(PASSWORD_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body(CURRENT, NEW))
				.exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(reload(owner).getPasswordHash()).isEqualTo(originalHash);
	}

	private UserEntity saveUser(String email) {
		return userRepository.saveAndFlush(new UserEntity(
				email, passwordEncoder.encode(CURRENT), "Jan", "Kowalski", SupportedCurrency.PLN,
				Instant.now(clock).minus(Duration.ofDays(1))));
	}

	private static String body(String currentPassword, String newPassword) {
		return """
				{"currentPassword": "%s", "newPassword": "%s"}""".formatted(currentPassword, newPassword);
	}

	private MvcTestResult changePassword(String token, String body) {
		return mvc.put().uri(PASSWORD_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.exchange();
	}

	private MvcTestResult login(String email, String password) {
		return mvc.post().uri(LOGIN_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s", "password": "%s"}""".formatted(email, password))
				.exchange();
	}

	// flush + clear: the assertions must read what is in the database, not the object cached in this transaction.
	private UserEntity reload(UserEntity user) {
		entityManager.flush();
		entityManager.clear();
		return userRepository.findById(user.getId()).orElseThrow();
	}

}
