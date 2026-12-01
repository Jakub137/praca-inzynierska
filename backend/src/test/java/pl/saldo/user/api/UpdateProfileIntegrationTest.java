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
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class UpdateProfileIntegrationTest {

	private static final String PROFILE_URI = "/api/v1/users/profile";
	private static final String ME_URI = "/api/v1/auth/me";
	private static final String OWNER_EMAIL = "profil.wlasciciel@example.com";
	private static final String OTHER_EMAIL = "profil.inny@example.com";
	private static final String STORED_HASH = "stored-hash";
	private static final String VALID_BODY = """
			{"firstName": "  Anna  ", "lastName": "Nowak", "defaultCurrency": "EUR"}""";

	private final MockMvcTester mvc;
	private final UserRepository userRepository;
	private final JwtService jwtService;
	private final Clock clock;
	private final EntityManager entityManager;

	@Autowired
	UpdateProfileIntegrationTest(MockMvcTester mvc, UserRepository userRepository, JwtService jwtService,
			Clock clock, EntityManager entityManager) {
		this.mvc = mvc;
		this.userRepository = userRepository;
		this.jwtService = jwtService;
		this.clock = clock;
		this.entityManager = entityManager;
	}

	@Test
	void shouldPersistProfileAndReturnItFromMe() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		String token = jwtService.generateToken(owner);

		MvcTestResult result = update(token, VALID_BODY);

		assertThat(result).hasStatus(HttpStatus.OK);
		UserEntity stored = reload(owner);
		assertThat(stored.getFirstName()).isEqualTo("Anna");
		assertThat(stored.getLastName()).isEqualTo("Nowak");
		assertThat(stored.getDefaultCurrency()).isEqualTo(SupportedCurrency.EUR);
		assertThat(stored.getEmail()).isEqualTo(OWNER_EMAIL);
		assertThat(stored.getPasswordHash()).isEqualTo(STORED_HASH);
		assertThat(stored.getUpdatedAt()).isAfter(stored.getCreatedAt());
		MvcTestResult me = mvc.get().uri(ME_URI).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange();
		assertThat(me).bodyJson().extractingPath("$.firstName").isEqualTo("Anna");
		assertThat(me).bodyJson().extractingPath("$.defaultCurrency").isEqualTo("EUR");
	}

	@Test
	void shouldModifyOnlyTokenOwnerEvenWhenBodyNamesAnotherUser() {
		UserEntity owner = saveUser(OWNER_EMAIL);
		UserEntity other = saveUser(OTHER_EMAIL);

		MvcTestResult result = update(jwtService.generateToken(owner), """
				{"id": "%s", "userId": "%s", "email": "%s", "passwordHash": "injected",
				"firstName": "Anna", "lastName": "Nowak", "defaultCurrency": "EUR"}"""
				.formatted(other.getId(), other.getId(), OTHER_EMAIL));

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$.id").isEqualTo(owner.getId().toString());
		UserEntity storedOwner = reload(owner);
		assertThat(storedOwner.getFirstName()).isEqualTo("Anna");
		assertThat(storedOwner.getEmail()).isEqualTo(OWNER_EMAIL);
		assertThat(storedOwner.getPasswordHash()).isEqualTo(STORED_HASH);
		assertUnchanged(reload(other), OTHER_EMAIL);
	}

	@Test
	void shouldReturn401WithoutTokenAndChangeNothing() {
		UserEntity owner = saveUser(OWNER_EMAIL);

		MvcTestResult result = mvc.put().uri(PROFILE_URI)
				.contentType(MediaType.APPLICATION_JSON)
				.content(VALID_BODY)
				.exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		assertUnchanged(reload(owner), OWNER_EMAIL);
	}

	@Test
	void shouldReturn400AndChangeNothingForInvalidProfile() {
		UserEntity owner = saveUser(OWNER_EMAIL);

		MvcTestResult result = update(jwtService.generateToken(owner), """
				{"firstName": "Anna", "lastName": "", "defaultCurrency": "EUR"}""");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("lastName");
		assertUnchanged(reload(owner), OWNER_EMAIL);
	}

	private UserEntity saveUser(String email) {
		return userRepository.saveAndFlush(new UserEntity(
				email, STORED_HASH, "Jan", "Kowalski", SupportedCurrency.PLN,
				Instant.now(clock).minus(Duration.ofDays(1))));
	}

	private MvcTestResult update(String token, String body) {
		return mvc.put().uri(PROFILE_URI)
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

	private static void assertUnchanged(UserEntity user, String email) {
		assertThat(user.getEmail()).isEqualTo(email);
		assertThat(user.getFirstName()).isEqualTo("Jan");
		assertThat(user.getLastName()).isEqualTo("Kowalski");
		assertThat(user.getDefaultCurrency()).isEqualTo(SupportedCurrency.PLN);
		assertThat(user.getPasswordHash()).isEqualTo(STORED_HASH);
	}

}
