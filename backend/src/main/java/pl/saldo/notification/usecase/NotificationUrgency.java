package pl.saldo.notification.usecase;

// The declaration order is the order on the list, the most urgent group first.
enum NotificationUrgency {

	OVERDUE_PAYMENT,
	EXCEEDED_LIMIT,
	UPCOMING_PAYMENT,
	LIMIT_WARNING

}
