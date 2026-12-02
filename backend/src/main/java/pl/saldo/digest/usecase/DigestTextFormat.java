package pl.saldo.digest.usecase;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class DigestTextFormat {

	private static final Locale LOCALE = Locale.forLanguageTag("pl-PL");
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy", LOCALE);
	private static final int FRACTION_DIGITS = 2;
	// The no-break space keeps the amount and the currency symbol on one line.
	private static final String NO_BREAK_SPACE = "\u00A0";
	private static final String CURRENCY_SYMBOL = "zł";
	private static final String PERIOD_SEPARATOR = " - ";

	private DigestTextFormat() {
	}

	static String money(BigDecimal amount) {
		// NumberFormat is not thread-safe, so a new instance is created on every call.
		NumberFormat format = NumberFormat.getNumberInstance(LOCALE);
		format.setMinimumFractionDigits(FRACTION_DIGITS);
		format.setMaximumFractionDigits(FRACTION_DIGITS);
		return format.format(amount) + NO_BREAK_SPACE + CURRENCY_SYMBOL;
	}

	// Both ends included (Monday and Sunday).
	static String period(WeeklyDigestPeriod period) {
		return DATE_FORMAT.format(period.start()) + PERIOD_SEPARATOR + DATE_FORMAT.format(period.lastDay());
	}

}
