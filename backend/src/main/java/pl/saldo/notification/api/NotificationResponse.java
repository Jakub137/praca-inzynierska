package pl.saldo.notification.api;

import java.time.LocalDate;

import pl.saldo.notification.domain.NotificationType;

// relatedId: category id for limit alerts, recurring payment id for PAYMENT_DUE.
// date: today for limit alerts, the due date for PAYMENT_DUE.
public record NotificationResponse(
		NotificationType type,
		String title,
		String message,
		Long relatedId,
		LocalDate date) {

}
