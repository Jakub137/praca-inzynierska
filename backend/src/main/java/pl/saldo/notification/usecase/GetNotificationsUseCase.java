package pl.saldo.notification.usecase;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.budget.api.BudgetUsageResponse;
import pl.saldo.budget.domain.BudgetStatus;
import pl.saldo.budget.usecase.GetBudgetUsageQuery;
import pl.saldo.budget.usecase.GetBudgetUsageUseCase;
import pl.saldo.notification.api.NotificationResponse;
import pl.saldo.notification.domain.NotificationType;
import pl.saldo.recurring.domain.RecurringPaymentEntity;
import pl.saldo.recurring.infrastructure.RecurringPaymentRepository;
import pl.saldo.shared.config.BusinessTime;
import pl.saldo.user.usecase.CurrentUserFinder;

@Service
public class GetNotificationsUseCase {

	private static final int PAYMENT_REMINDER_DAYS = 7;

	private final GetBudgetUsageUseCase getBudgetUsageUseCase;
	private final RecurringPaymentRepository recurringPaymentRepository;
	private final CurrentUserFinder currentUserFinder;
	private final Clock clock;

	public GetNotificationsUseCase(
			GetBudgetUsageUseCase getBudgetUsageUseCase,
			RecurringPaymentRepository recurringPaymentRepository,
			CurrentUserFinder currentUserFinder,
			Clock clock) {
		this.getBudgetUsageUseCase = getBudgetUsageUseCase;
		this.recurringPaymentRepository = recurringPaymentRepository;
		this.currentUserFinder = currentUserFinder;
		this.clock = clock;
	}

	// Computed on every call: nothing is stored, so there is no "read" state.
	@Transactional(readOnly = true)
	public List<NotificationResponse> execute(UUID userId) {
		LocalDate today = LocalDate.now(clock.withZone(BusinessTime.ZONE));
		boolean limitAlertsEnabled = currentUserFinder.find(userId).isBudgetAlertsEnabled();
		Stream<RankedNotification> limitAlerts = limitAlertsEnabled ? limitAlerts(userId, today) : Stream.empty();
		return Stream.concat(limitAlerts, paymentReminders(userId, today))
				.sorted(RankedNotification.byUrgency())
				.map(RankedNotification::notification)
				.toList();
	}

	private Stream<RankedNotification> limitAlerts(UUID userId, LocalDate today) {
		GetBudgetUsageQuery currentMonth = new GetBudgetUsageQuery(today.getMonthValue(), today.getYear());
		return getBudgetUsageUseCase.execute(userId, currentMonth).stream()
				.filter(usage -> usage.status() != BudgetStatus.NORMAL)
				.map(usage -> toLimitAlert(usage, today));
	}

	private Stream<RankedNotification> paymentReminders(UUID userId, LocalDate today) {
		return recurringPaymentRepository
				.findAllByUserIdAndNextDueDateLessThanEqual(userId, today.plusDays(PAYMENT_REMINDER_DAYS))
				.stream()
				.map(payment -> toPaymentReminder(payment, today));
	}

	private static RankedNotification toLimitAlert(BudgetUsageResponse usage, LocalDate today) {
		boolean exceeded = usage.status() == BudgetStatus.EXCEEDED;
		NotificationResponse response = new NotificationResponse(
				exceeded ? NotificationType.LIMIT_EXCEEDED : NotificationType.LIMIT_WARNING,
				exceeded ? NotificationMessages.EXCEEDED_TITLE : NotificationMessages.WARNING_TITLE,
				NotificationMessages.limit(usage),
				usage.categoryId(),
				today);
		NotificationUrgency urgency = exceeded ? NotificationUrgency.EXCEEDED_LIMIT : NotificationUrgency.LIMIT_WARNING;
		return new RankedNotification(urgency, usage.percentage(), usage.categoryName(), response);
	}

	private static RankedNotification toPaymentReminder(RecurringPaymentEntity payment, LocalDate today) {
		boolean overdue = payment.getNextDueDate().isBefore(today);
		long daysUntilDue = ChronoUnit.DAYS.between(today, payment.getNextDueDate());
		NotificationResponse response = new NotificationResponse(
				NotificationType.PAYMENT_DUE,
				overdue ? NotificationMessages.OVERDUE_TITLE : NotificationMessages.UPCOMING_TITLE,
				NotificationMessages.payment(
						payment.getName(), payment.getAmount(), payment.getCurrency(), daysUntilDue),
				payment.getId(),
				payment.getNextDueDate());
		NotificationUrgency urgency =
				overdue ? NotificationUrgency.OVERDUE_PAYMENT : NotificationUrgency.UPCOMING_PAYMENT;
		return new RankedNotification(urgency, BigDecimal.ZERO, payment.getName(), response);
	}

}
