package pl.saldo.shared.text;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class MoneyTextFormat {

	private static final Locale LOCALE = Locale.forLanguageTag("pl-PL");
	private static final int FRACTION_DIGITS = 2;
	// The no-break space keeps the amount and the currency symbol on one line.
	private static final String NO_BREAK_SPACE = "\u00A0";
	private static final String PLN_SYMBOL = "zł";

	private MoneyTextFormat() {
	}

	public static String pln(BigDecimal amount) {
		return withSymbol(amount, PLN_SYMBOL);
	}

	public static String withSymbol(BigDecimal amount, String symbol) {
		return decimal(amount) + NO_BREAK_SPACE + symbol;
	}

	// NumberFormat is not thread-safe, so a new instance is created on every call.
	public static String decimal(BigDecimal value) {
		NumberFormat format = NumberFormat.getNumberInstance(LOCALE);
		format.setMinimumFractionDigits(FRACTION_DIGITS);
		format.setMaximumFractionDigits(FRACTION_DIGITS);
		return format.format(value);
	}

}
