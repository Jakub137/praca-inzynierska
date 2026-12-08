package pl.saldo.notification.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import pl.saldo.budget.api.BudgetUsageResponse;
import pl.saldo.budget.domain.BudgetStatus;
import pl.saldo.budget.usecase.GetBudgetUsageQuery;
import pl.saldo.budget.usecase.GetBudgetUsageUseCase;
import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.notification.api.NotificationResponse;
import pl.saldo.notification.domain.NotificationType;
import pl.saldo.recurring.domain.PaymentFrequency;
import pl.saldo.recurring.domain.RecurringPaymentEntity;
import pl.saldo.recurring.infrastructure.RecurringPaymentRepository;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.usecase.CurrentUserFinder;

@ExtendWith(MockitoExtension.class)
class GetNotificationsUseCaseTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
	private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

	@Mock
	private GetBudgetUsageUseCase getBudgetUsageUseCase;

	@Mock
	private RecurringPaymentRepository recurringPaymentRepository;

	@Mock
	private CurrentUserFinder currentUserFinder;

	private GetNotificationsUseCase useCase;
	private UserEntity user;

	@BeforeEach
	void setUp() {
		useCase = useCase(NOW);
		user = new UserEntity("jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN, NOW);
		given(currentUserFinder.find(USER_ID)).willReturn(user);
	}

	@Test
	void shouldBuildExceededLimitAlert() {
		givenLimits(usage(2L, "Rozrywka", "500.00", "584.20", "116.84", BudgetStatus.EXCEEDED));

		assertThat(useCase.execute(USER_ID)).containsExactly(new NotificationResponse(
				NotificationType.LIMIT_EXCEEDED, "Przekroczony limit",
				"Limit w kategorii Rozrywka przekroczony o 84,20\u00A0zł", 2L, TODAY));
	}

	@Test
	void shouldReportFullyUsedLimitWithoutZeroOverage() {
		givenLimits(usage(2L, "Rozrywka", "500.00", "500.00", "100.00", BudgetStatus.EXCEEDED));

		assertThat(useCase.execute(USER_ID))
				.extracting(NotificationResponse::message)
				.containsExactly("Wykorzystano 100% limitu w kategorii Rozrywka");
	}

	@Test
	void shouldBuildWarningWithTruncatedPercentAndSkipNormalLimits() {
		givenLimits(
				usage(1L, "Jedzenie", "1000.00", "100.00", "10.00", BudgetStatus.NORMAL),
				usage(2L, "Rozrywka", "1000.00", "846.00", "84.60", BudgetStatus.WARNING));

		assertThat(useCase.execute(USER_ID)).containsExactly(new NotificationResponse(
				NotificationType.LIMIT_WARNING, "Limit bliski wyczerpania",
				"Wykorzystano 84% limitu w kategorii Rozrywka", 2L, TODAY));
	}

	@Test
	void shouldNeverShowHundredPercentInWarning() {
		givenLimits(usage(2L, "Rozrywka", "100000.00", "99999.99", "100.00", BudgetStatus.WARNING));

		assertThat(useCase.execute(USER_ID))
				.extracting(NotificationResponse::message)
				.containsExactly("Wykorzystano 99% limitu w kategorii Rozrywka");
	}

	@Test
	void shouldBuildReminderForPaymentDueInSeveralDays() {
		givenLimits();
		givenPayments(payment(7L, "Netflix", "43.00", SupportedCurrency.PLN, TODAY.plusDays(3)));

		assertThat(useCase.execute(USER_ID)).containsExactly(new NotificationResponse(
				NotificationType.PAYMENT_DUE, "Nadchodząca płatność",
				"Netflix – płatność za 3 dni: 43,00\u00A0zł", 7L, TODAY.plusDays(3)));
	}

	@Test
	void shouldWordTodayTomorrowAndOverduePayments() {
		givenLimits();
		givenPayments(
				payment(1L, "A", "1.00", SupportedCurrency.PLN, TODAY.minusDays(3)),
				payment(2L, "B", "1.00", SupportedCurrency.PLN, TODAY.minusDays(1)),
				payment(3L, "C", "1.00", SupportedCurrency.PLN, TODAY),
				payment(4L, "D", "1.00", SupportedCurrency.PLN, TODAY.plusDays(1)));

		assertThat(useCase.execute(USER_ID))
				.extracting(NotificationResponse::message)
				.containsExactly(
						"A – płatność zaległa od 3 dni: 1,00\u00A0zł",
						"B – płatność zaległa od 1 dnia: 1,00\u00A0zł",
						"C – płatność dzisiaj: 1,00\u00A0zł",
						"D – płatność jutro: 1,00\u00A0zł");
	}

	@Test
	void shouldShowForeignAmountWithCurrencyCode() {
		givenLimits();
		givenPayments(payment(7L, "Spotify", "10.00", SupportedCurrency.EUR, TODAY.plusDays(2)));

		assertThat(useCase.execute(USER_ID))
				.extracting(NotificationResponse::message)
				.containsExactly("Spotify – płatność za 2 dni: 10,00\u00A0EUR");
	}

	@Test
	void shouldSkipLimitAlertsWhenDisabledByUser() {
		user.updatePreferences(false, true, false, Theme.LIGHT, NOW);
		givenPayments(payment(7L, "Netflix", "43.00", SupportedCurrency.PLN, TODAY));

		assertThat(useCase.execute(USER_ID))
				.extracting(NotificationResponse::type)
				.containsExactly(NotificationType.PAYMENT_DUE);
		then(getBudgetUsageUseCase).shouldHaveNoInteractions();
	}

	@Test
	void shouldOrderByGroupThenByTieBreakers() {
		givenLimits(
				usage(10L, "Warning low", "100.00", "81.00", "81.00", BudgetStatus.WARNING),
				usage(11L, "Warning high", "100.00", "95.00", "95.00", BudgetStatus.WARNING),
				usage(12L, "Ćwiczenia", "100.00", "120.00", "120.00", BudgetStatus.EXCEEDED),
				usage(13L, "Czynsz", "100.00", "120.00", "120.00", BudgetStatus.EXCEEDED),
				usage(14L, "Zakupy", "100.00", "150.00", "150.00", BudgetStatus.EXCEEDED));
		givenPayments(
				payment(1L, "Upcoming later", "1.00", SupportedCurrency.PLN, TODAY.plusDays(5)),
				payment(2L, "Żłobek", "1.00", SupportedCurrency.PLN, TODAY.plusDays(2)),
				payment(3L, "Zumba", "1.00", SupportedCurrency.PLN, TODAY.plusDays(2)),
				payment(4L, "Overdue newer", "1.00", SupportedCurrency.PLN, TODAY.minusDays(1)),
				payment(5L, "Overdue older", "1.00", SupportedCurrency.PLN, TODAY.minusDays(9)));

		assertThat(useCase.execute(USER_ID))
				.extracting(NotificationResponse::relatedId)
				.containsExactly(5L, 4L, 14L, 13L, 12L, 3L, 2L, 1L, 11L, 10L);
	}

	@Test
	void shouldUseTheWarsawDayAtYearBoundary() {
		useCase = useCase(Instant.parse("2026-12-31T23:30:00Z"));
		given(getBudgetUsageUseCase.execute(USER_ID, new GetBudgetUsageQuery(1, 2027))).willReturn(List.of());
		given(recurringPaymentRepository
				.findAllByUserIdAndNextDueDateLessThanEqual(USER_ID, LocalDate.of(2027, 1, 8)))
				.willReturn(List.of());

		assertThat(useCase.execute(USER_ID)).isEmpty();
	}

	private GetNotificationsUseCase useCase(Instant now) {
		return new GetNotificationsUseCase(getBudgetUsageUseCase, recurringPaymentRepository, currentUserFinder,
				Clock.fixed(now, ZoneOffset.UTC));
	}

	private void givenLimits(BudgetUsageResponse... limits) {
		given(getBudgetUsageUseCase.execute(USER_ID, new GetBudgetUsageQuery(12, 2026))).willReturn(List.of(limits));
	}

	private void givenPayments(RecurringPaymentEntity... payments) {
		given(recurringPaymentRepository.findAllByUserIdAndNextDueDateLessThanEqual(USER_ID, TODAY.plusDays(7)))
				.willReturn(List.of(payments));
	}

	private static BudgetUsageResponse usage(
			Long categoryId, String name, String limit, String spent, String percentage, BudgetStatus status) {
		return new BudgetUsageResponse(categoryId, name, new BigDecimal(limit), new BigDecimal(spent),
				new BigDecimal(percentage), status);
	}

	private static RecurringPaymentEntity payment(
			Long id, String name, String amount, SupportedCurrency currency, LocalDate dueDate) {
		RecurringPaymentEntity payment = new RecurringPaymentEntity(USER_ID, name, new BigDecimal(amount), currency,
				PaymentFrequency.MONTHLY, dueDate,
				new CategoryEntity(USER_ID, "Rozrywka", null, TransactionType.EXPENSE), NOW);
		ReflectionTestUtils.setField(payment, "id", id);
		return payment;
	}

}
