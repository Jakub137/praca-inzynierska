package pl.saldo.notification.usecase;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;

import pl.saldo.notification.api.NotificationResponse;

// A response together with the values needed only for sorting.
record RankedNotification(
		NotificationUrgency urgency,
		BigDecimal percentage,
		String name,
		NotificationResponse notification) {

	// One comparator for all groups: limit alerts share the same date (today), so the percentage decides,
	// and payments share the same percentage (zero), so the due date and then the name decide.
	static Comparator<RankedNotification> byUrgency() {
		Collator polish = Collator.getInstance(Locale.forLanguageTag("pl-PL"));
		Comparator<RankedNotification> byGroup = Comparator.comparing(RankedNotification::urgency);
		return byGroup
				.thenComparing(ranked -> ranked.notification().date())
				.thenComparing(RankedNotification::percentage, Comparator.reverseOrder())
				.thenComparing(RankedNotification::name, polish)
				.thenComparing(ranked -> ranked.notification().relatedId());
	}

}
