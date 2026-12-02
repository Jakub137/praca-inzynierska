package pl.saldo.report.usecase;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class ReportTextFormat {

	private static final Locale LOCALE = Locale.forLanguageTag("pl-PL");
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy", LOCALE);
	private static final int FRACTION_DIGITS = 2;
	// The no-break space keeps the amount and the currency symbol on one line.
	private static final String NO_BREAK_SPACE = "\u00A0";
	private static final String CURRENCY_SYMBOL = "zł";
	private static final String PERIOD_SEPARATOR = " - ";

	private ReportTextFormat() {
	}

	static String money(BigDecimal amount) {
		return decimal(amount) + NO_BREAK_SPACE + CURRENCY_SYMBOL;
	}

	static String percent(BigDecimal value) {
		return decimal(value) + "%";
	}

	// The whole calendar month, both ends included.
	static String period(YearMonth month) {
		return DATE_FORMAT.format(month.atDay(1)) + PERIOD_SEPARATOR + DATE_FORMAT.format(month.atEndOfMonth());
	}

	// NumberFormat is not thread-safe, so a new instance is created on every call.
	private static String decimal(BigDecimal value) {
		NumberFormat format = NumberFormat.getNumberInstance(LOCALE);
		format.setMinimumFractionDigits(FRACTION_DIGITS);
		format.setMaximumFractionDigits(FRACTION_DIGITS);
		return format.format(value);
	}

}
