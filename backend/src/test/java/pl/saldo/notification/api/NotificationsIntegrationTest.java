package pl.saldo.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.budget.domain.BudgetLimitEntity;
import pl.saldo.budget.infrastructure.BudgetLimitRepository;
import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.category.infrastructure.CategoryRepository;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.recurring.domain.PaymentFrequency;
import pl.saldo.recurring.domain.RecurringPaymentEntity;
import pl.saldo.recurring.infrastructure.RecurringPaymentRepository;
import pl.saldo.shared.config.BusinessTime;
import pl.saldo.shared.security.JwtService;
import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class NotificationsIntegrationTest {

	private static final String NOTIFICATIONS_URI = "/api/v1/notifications";

	private final MockMvcTester mvc;
	private final UserRepository userRepository;
	private final CategoryRepository categoryRepository;
	private final BudgetLimitRepository budgetLimitRepository;
	private final TransactionRepository transactionRepository;
	private final RecurringPaymentRepository recurringPaymentRepository;
	private final JwtService jwtService;
	private final Clock clock;

	private UserEntity owner;
	private UserEntity other;
	private LocalDate today;

	@Autowired
	NotificationsIntegrationTest(MockMvcTester mvc, UserRepository userRepository,
			CategoryRepository categoryRepository, BudgetLimitRepository budgetLimitRepository,
			TransactionRepository transactionRepository, RecurringPaymentRepository recurringPaymentRepository,
			JwtService jwtService, Clock clock) {
		this.mvc = mvc;
		this.userRepository = userRepository;
		this.categoryRepository = categoryRepository;
		this.budgetLimitRepository = budgetLimitRepository;
		this.transactionRepository = transactionRepository;
		this.recurringPaymentRepository = recurringPaymentRepository;
		this.jwtService = jwtService;
		this.clock = clock;
	}

	@BeforeEach
	void setUp() {
		owner = saveUser("owner@example.com");
		other = saveUser("other@example.com");
		today = LocalDate.now(clock.withZone(BusinessTime.ZONE));
	}

	@Test
	void shouldShowOnlyOwnNotifications() {
		saveExceededLimit(owner, "Rozrywka");
		savePayment(owner, "Netflix", today.plusDays(3));
		saveExceededLimit(other, "Cudza kategoria");
		savePayment(other, "Cudza płatność", today.plusDays(1));

		MvcTestResult result = getNotifications(owner);

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$[*].message").isEqualTo(List.of(
				"Limit w kategorii Rozrywka przekroczony o 84,20\u00A0zł",
				"Netflix – płatność za 3 dni: 43,00\u00A0zł"));
	}

	@Test
	void shouldIncludeOverduePaymentsAndThoseDueWithinSevenDays() {
		savePayment(owner, "Za osiem dni", today.plusDays(8));
		savePayment(owner, "Za siedem dni", today.plusDays(7));
		savePayment(owner, "Zaległa", today.minusDays(30));

		MvcTestResult result = getNotifications(owner);

		assertThat(result).bodyJson().extractingPath("$[*].date").isEqualTo(List.of(
				today.minusDays(30).toString(), today.plusDays(7).toString()));
	}

	@Test
	void shouldHideLimitAlertsButKeepPaymentsWhenAlertsAreDisabled() {
		owner.updatePreferences(false, true, false, Theme.LIGHT, Instant.now(clock));
		userRepository.saveAndFlush(owner);
		saveExceededLimit(owner, "Rozrywka");
		savePayment(owner, "Netflix", today);

		MvcTestResult result = getNotifications(owner);

		assertThat(result).bodyJson().extractingPath("$[*].type").isEqualTo(List.of("PAYMENT_DUE"));
	}

	@Test
	void shouldReturnEmptyListForUserWithNothingToReport() {
		savePayment(other, "Cudza płatność", today);

		MvcTestResult result = getNotifications(owner);

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyText().isEqualTo("[]");
	}

	private MvcTestResult getNotifications(UserEntity user) {
		return mvc.get().uri(NOTIFICATIONS_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user))
				.exchange();
	}

	private UserEntity saveUser(String email) {
		return userRepository.saveAndFlush(new UserEntity(
				email, "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN, Instant.now(clock)));
	}

	private CategoryEntity saveCategory(UserEntity user, String name) {
		return categoryRepository.saveAndFlush(new CategoryEntity(user.getId(), name, null, TransactionType.EXPENSE));
	}

	// Limit of 100.00 in the current month with 184.20 spent today.
	private void saveExceededLimit(UserEntity user, String categoryName) {
		CategoryEntity category = saveCategory(user, categoryName);
		budgetLimitRepository.saveAndFlush(new BudgetLimitEntity(user.getId(), category.getId(),
				today.getMonthValue(), today.getYear(), new BigDecimal("100.00"), Instant.now(clock)));
		BigDecimal spent = new BigDecimal("184.20");
		transactionRepository.saveAndFlush(new TransactionEntity(user.getId(), category, spent, SupportedCurrency.PLN,
				spent, new BigDecimal("1.0000"), today, null, TransactionType.EXPENSE, Instant.now(clock)));
	}

	private void savePayment(UserEntity user, String name, LocalDate dueDate) {
		recurringPaymentRepository.saveAndFlush(new RecurringPaymentEntity(user.getId(), name,
				new BigDecimal("43.00"), SupportedCurrency.PLN, PaymentFrequency.MONTHLY, dueDate,
				saveCategory(user, "Kategoria " + name), Instant.now(clock)));
	}

}
