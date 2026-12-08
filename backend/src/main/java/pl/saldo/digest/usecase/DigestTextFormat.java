package pl.saldo.digest.usecase;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class DigestTextFormat {

	private static final Locale LOCALE = Locale.forLanguageTag("pl-PL");
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy", LOCALE);
	private static final String PERIOD_SEPARATOR = " - ";

	private DigestTextFormat() {
	}

	// Both ends included (Monday and Sunday).
	static String period(WeeklyDigestPeriod period) {
		return DATE_FORMAT.format(period.start()) + PERIOD_SEPARATOR + DATE_FORMAT.format(period.lastDay());
	}

}
