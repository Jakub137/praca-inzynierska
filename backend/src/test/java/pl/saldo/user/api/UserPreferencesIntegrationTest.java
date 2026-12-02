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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import pl.saldo.TestcontainersConfiguration;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.security.JwtService;
import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class UserPreferencesIntegrationTest {

	private static final String PREFERENCES_URI = "/api/v1/users/preferences";
	private static final String REGISTER_URI = "/api/v1/auth/register";
	private static final String OWNER_EMAIL = "preferencje.wlasciciel@example.com";
	private static final String OTHER_EMAIL = "preferencje.inny@example.com";
	private static final String STORED_HASH = "stored-hash";
	private static final String CHANGED_BODY = """
			{"budgetAlertsEnabled": false, "aiSuggestionsEnabled": false,
			"weeklyEmailDigestEnabled": true, "theme": "SYSTEM"}""";

	private final MockMvcTester mvc;
	private final UserRepository userRepository;
	private final JwtService jwtService;
	private final Clock clock;
	private final EntityManager entityManager;

	@Autowired
	UserPreferencesIntegrationTest(MockMvcTester mvc, UserRepository userRepository, JwtService jwtService,
			Clock clock, EntityManager entityManager) {
		this.mvc = mvc;
		this.userRepository = userRepository;
		this.jwtService = jwtService;
		this.clock = clock;
		this.entityManager = entityManager;
	}

	@Test
	void shouldStoreAndReturnDefaultsForNewlyRegisteredUser() {
		MvcTestResult registration = mvc.post().uri(REGISTER_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"firstName": "Jan", "lastName": "Kowalski", "email": "%s", "password": "Secret#123"}"""
						.formatted(OWNER_EMAIL))
				.exchange();
		assertThat(registration).hasStatus(HttpStatus.CREATED);
		entityManager.flush();
		entityManager.clear();
		UserEntity stored = userRepository.findByEmailIgnoreCase(OWNER_EMAIL).orElseThrow();

		assertDefaults(stored);
		MvcTestResult result = getPreferences(jwtService.generateToken(stored));
		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$.budgetAlertsEnabled").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.aiSuggestionsEnabled").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.weeklyEmailDigestEnabled").isEqualTo(false);
		assertThat(result).bodyJson().extractingPath("$.theme").isEqualTo("LIGHT");
	}

	@Test
	void shouldPersistPreferencesAndReturnThemFromGet() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		String token = jwtService.generateToken(owner);

		MvcTestResult result = putPreferences(token, CHANGED_BODY);

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$.theme").isEqualTo("SYSTEM");
		UserEntity stored = reload(owner);
		assertThat(stored.isBudgetAlertsEnabled()).isFalse();
		assertThat(stored.isAiSuggestionsEnabled()).isFalse();
		assertThat(stored.isWeeklyEmailDigestEnabled()).isTrue();
		assertThat(stored.getTheme()).isEqualTo(Theme.SYSTEM);
		assertThat(stored.getUpdatedAt()).isAfter(stored.getCreatedAt());
		assertThat(stored.getEmail()).isEqualTo(OWNER_EMAIL);
		assertThat(stored.getPasswordHash()).isEqualTo(STORED_HASH);
		assertThat(stored.getFirstName()).isEqualTo("Jan");
		MvcTestResult read = getPreferences(token);
		assertThat(read).bodyJson().extractingPath("$.weeklyEmailDigestEnabled").isEqualTo(true);
		assertThat(read).bodyJson().extractingPath("$.theme").isEqualTo("SYSTEM");
	}

	@Test
	void shouldModifyOnlyTokenOwnerEvenWhenBodyNamesAnotherUser() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		UserEntity other = saveUser(OTHER_EMAIL);

		MvcTestResult result = putPreferences(jwtService.generateToken(owner), """
				{"id": "%s", "userId": "%s", "budgetAlertsEnabled": false, "aiSuggestionsEnabled": false,
				"weeklyEmailDigestEnabled": true, "theme": "DARK"}""".formatted(other.getId(), other.getId()));

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(reload(owner).getTheme()).isEqualTo(Theme.DARK);
		assertDefaults(reload(other));
	}

	@Test
	void shouldReturn401WithoutTokenAndChangeNothing() {
		UserEntity owner = saveUser(OWNER_EMAIL);

		MvcTestResult read = mvc.get().uri(PREFERENCES_URI).exchange();
		MvcTestResult write = mvc.put().uri(PREFERENCES_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content(CHANGED_BODY)
				.exchange();

		assertThat(read).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(write).hasStatus(HttpStatus.UNAUTHORIZED);
		assertDefaults(reload(owner));
	}

	@Test
	void shouldReturn400AndChangeNothingForUnknownTheme() {
		UserEntity owner = saveUser(OWNER_EMAIL);

		MvcTestResult result = putPreferences(jwtService.generateToken(owner), """
				{"budgetAlertsEnabled": false, "aiSuggestionsEnabled": false,
				"weeklyEmailDigestEnabled": true, "theme": "BLUE"}""");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertDefaults(reload(owner));
	}

	private UserEntity saveUser(String email) {
		return userRepository.saveAndFlush(new UserEntity(
				email, STORED_HASH, "Jan", "Kowalski", SupportedCurrency.PLN,
				Instant.now(clock).minus(Duration.ofDays(1))));
	}

	private MvcTestResult getPreferences(String token) {
		return mvc.get().uri(PREFERENCES_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.exchange();
	}

	private MvcTestResult putPreferences(String token, String body) {
		return mvc.put().uri(PREFERENCES_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.exchange();
	}

	// flush + clear: the assertions must read what is in the database, not the object cached in this transaction.
	private UserEntity reload(UserEntity user) {
		entityManager.flush();
		entityManager.clear();
		return userRepository.findById(user.getId()).orElseThrow();
	}

	private static void assertDefaults(UserEntity user) {
		assertThat(user.isBudgetAlertsEnabled()).isTrue();
		assertThat(user.isAiSuggestionsEnabled()).isTrue();
		assertThat(user.isWeeklyEmailDigestEnabled()).isFalse();
		assertThat(user.getTheme()).isEqualTo(Theme.LIGHT);
	}

}
