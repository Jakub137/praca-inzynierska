package pl.saldo.report.usecase;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import pl.saldo.shared.text.MoneyTextFormat;

final class ReportTextFormat {

	private static final Locale LOCALE = Locale.forLanguageTag("pl-PL");
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy", LOCALE);
	private static final String PERIOD_SEPARATOR = " - ";

	private ReportTextFormat() {
	}

	static String percent(BigDecimal value) {
		return MoneyTextFormat.decimal(value) + "%";
	}

	// The whole calendar month, both ends included.
	static String period(YearMonth month) {
		return DATE_FORMAT.format(month.atDay(1)) + PERIOD_SEPARATOR + DATE_FORMAT.format(month.atEndOfMonth());
	}

}
