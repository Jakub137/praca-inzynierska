package pl.saldo.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.stream.Stream;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.budget.infrastructure.BudgetLimitRepository;
import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.category.infrastructure.CategoryRepository;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AccessControlIntegrationTest {

	private static final String LIMITS_URI = "/api/v1/budget-limits";
	private static final String CATEGORIES_URI = "/api/v1/categories";
	private static final String TRANSACTIONS_URI = "/api/v1/transactions";
	private static final String SOME_UUID = "00000000-0000-0000-0000-000000000001";
	private static final String OWN_CATEGORY_NAME = "Moja kategoria";
	private static final String FOREIGN_CATEGORY_NAME = "Cudza kategoria";
	private static final LocalDate TRANSACTION_DATE = LocalDate.of(2026, 11, 10);

	private final MockMvcTester mvc;
	private final UserRepository userRepository;
	private final CategoryRepository categoryRepository;
	private final BudgetLimitRepository budgetLimitRepository;
	private final TransactionRepository transactionRepository;
	private final JwtService jwtService;
	private final Clock clock;

	private UserEntity user;
	private UserEntity otherUser;

	@Autowired
	AccessControlIntegrationTest(MockMvcTester mvc, UserRepository userRepository,
			CategoryRepository categoryRepository, BudgetLimitRepository budgetLimitRepository,
			TransactionRepository transactionRepository, JwtService jwtService, Clock clock) {
		this.mvc = mvc;
		this.userRepository = userRepository;
		this.categoryRepository = categoryRepository;
		this.budgetLimitRepository = budgetLimitRepository;
		this.transactionRepository = transactionRepository;
		this.jwtService = jwtService;
		this.clock = clock;
	}

	@BeforeEach
	void setUp() {
		user = userRepository.saveAndFlush(new UserEntity(
				"jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN,
				Instant.now(clock)));
		otherUser = userRepository.saveAndFlush(new UserEntity(
				"anna.nowak@example.com", "stored-hash", "Anna", "Nowak", SupportedCurrency.PLN,
				Instant.now(clock)));
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("protectedEndpoints")
	void shouldReturn401WithoutToken(HttpMethod method, String uri) {
		MvcTestResult result = mvc.method(method).uri(uri).exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Brak autoryzacji");
	}

	@Test
	void shouldReturn404AndSaveNothingWhenLimitCategoryBelongsToAnotherUser() {
		CategoryEntity foreign = categoryRepository.saveAndFlush(
				new CategoryEntity(otherUser.getId(), FOREIGN_CATEGORY_NAME, null, TransactionType.EXPENSE));

		MvcTestResult result = mvc.post().uri(LIMITS_URI)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"categoryId": %d, "month": 11, "year": 2026, "limitAmount": 500.00}
						""".formatted(foreign.getId()))
				.exchange();

		assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Nie znaleziono zasobu");
		assertThat(budgetLimitRepository.findAll())
				.noneMatch(limit -> limit.getUserId().equals(user.getId()));
	}

	@Test
	void shouldReturn404AndKeepCategoryWhenOwnTransactionIsMovedToAnotherUsersCategory() {
		CategoryEntity own = categoryRepository.saveAndFlush(
				new CategoryEntity(user.getId(), OWN_CATEGORY_NAME, null, TransactionType.EXPENSE));
		CategoryEntity foreign = categoryRepository.saveAndFlush(
				new CategoryEntity(otherUser.getId(), FOREIGN_CATEGORY_NAME, null, TransactionType.EXPENSE));
		// PLN with rate 1: the category is checked before any exchange rate is needed.
		TransactionEntity transaction = transactionRepository.saveAndFlush(new TransactionEntity(
				user.getId(), own, new BigDecimal("100.00"), SupportedCurrency.PLN, new BigDecimal("100.00"),
				BigDecimal.ONE, TRANSACTION_DATE, "Zakupy", TransactionType.EXPENSE, Instant.now(clock)));

		MvcTestResult result = mvc.put().uri(TRANSACTIONS_URI + "/" + transaction.getId())
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"amount": 100.00, "currency": "PLN", "categoryId": %d, "date": "%s", "description": "Zakupy", "type": "EXPENSE"}
						""".formatted(foreign.getId(), TRANSACTION_DATE))
				.exchange();

		assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Nie znaleziono zasobu");
		assertThat(transactionRepository.findById(transaction.getId()).orElseThrow().getCategory().getId())
				.isEqualTo(own.getId());
	}

	@Test
	void shouldListOwnCustomCategoryButNeverAnotherUsersCategory() {
		categoryRepository.saveAndFlush(
				new CategoryEntity(user.getId(), OWN_CATEGORY_NAME, null, TransactionType.EXPENSE));
		categoryRepository.saveAndFlush(
				new CategoryEntity(otherUser.getId(), FOREIGN_CATEGORY_NAME, null, TransactionType.EXPENSE));

		MvcTestResult result = mvc.get().uri(CATEGORIES_URI)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.exchange();

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$[*].name")
				.asInstanceOf(InstanceOfAssertFactories.list(String.class))
				.contains(OWN_CATEGORY_NAME)
				.doesNotContain(FOREIGN_CATEGORY_NAME);
	}

	private String bearer() {
		return "Bearer " + jwtService.generateToken(user);
	}

	// Every endpoint except the public ones (register, login, password reset, health, Swagger).
	// Path variables are fixed values: the security filter answers before any lookup.
	private static Stream<Arguments> protectedEndpoints() {
		return Stream.of(
				arguments(HttpMethod.GET, "/api/v1/auth/me"),
				arguments(HttpMethod.GET, "/api/v1/users/preferences"),
				arguments(HttpMethod.PUT, "/api/v1/users/preferences"),
				arguments(HttpMethod.PUT, "/api/v1/users/profile"),
				arguments(HttpMethod.PUT, "/api/v1/users/password"),
				arguments(HttpMethod.GET, CATEGORIES_URI),
				arguments(HttpMethod.POST, CATEGORIES_URI),
				arguments(HttpMethod.GET, "/api/v1/transactions"),
				arguments(HttpMethod.POST, "/api/v1/transactions"),
				arguments(HttpMethod.POST, "/api/v1/transactions/import"),
				arguments(HttpMethod.GET, "/api/v1/transactions/" + SOME_UUID),
				arguments(HttpMethod.PUT, "/api/v1/transactions/" + SOME_UUID),
				arguments(HttpMethod.DELETE, "/api/v1/transactions/" + SOME_UUID),
				arguments(HttpMethod.POST, LIMITS_URI),
				arguments(HttpMethod.GET, LIMITS_URI + "/usage"),
				arguments(HttpMethod.GET, "/api/v1/savings-goals"),
				arguments(HttpMethod.POST, "/api/v1/savings-goals"),
				arguments(HttpMethod.PUT, "/api/v1/savings-goals/1"),
				arguments(HttpMethod.DELETE, "/api/v1/savings-goals/1"),
				arguments(HttpMethod.POST, "/api/v1/savings-goals/1/deposit"),
				arguments(HttpMethod.GET, "/api/v1/recurring-payments"),
				arguments(HttpMethod.POST, "/api/v1/recurring-payments"),
				arguments(HttpMethod.GET, "/api/v1/dashboard/summary"),
				arguments(HttpMethod.GET, "/api/v1/analytics/monthly-balance"),
				arguments(HttpMethod.GET, "/api/v1/analytics/category-distribution"),
				arguments(HttpMethod.POST, "/api/v1/ai/suggest-category"),
				arguments(HttpMethod.GET, "/api/v1/ai/dashboard-insight"),
				arguments(HttpMethod.GET, "/api/v1/notifications"),
				arguments(HttpMethod.GET, "/api/v1/currency/rates"),
				arguments(HttpMethod.GET, "/api/v1/reports/transactions/csv"),
				arguments(HttpMethod.GET, "/api/v1/reports/monthly/pdf"));
	}

}
