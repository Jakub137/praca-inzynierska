package pl.saldo.report.usecase;

import java.math.BigDecimal;
import java.math.RoundingMode;

// Polish Excel turns "12.05" into a date, so numbers use a decimal comma and no thousands separator.
public final class CsvCellFormatter {

	private static final int MONEY_SCALE = 2;
	private static final int RATE_SCALE = 4;
	private static final char DOT = '.';
	private static final char DECIMAL_COMMA = ',';
	// Characters that make a spreadsheet read a cell as a formula (OWASP "CSV Injection"), including tab and CR.
	private static final String FORMULA_TRIGGERS = "=+-@\t\r";
	private static final String FORMULA_GUARD = "'";

	private CsvCellFormatter() {
	}

	public static String money(BigDecimal value) {
		return decimal(value, MONEY_SCALE);
	}

	public static String rate(BigDecimal value) {
		return decimal(value, RATE_SCALE);
	}

	// Only free text goes through here (description, category name). Amounts are positive, so they never start with
	// a trigger character.
	public static String text(String value) {
		if (value == null || value.isEmpty()) {
			return "";
		}
		return FORMULA_TRIGGERS.indexOf(value.charAt(0)) >= 0 ? FORMULA_GUARD + value : value;
	}

	private static String decimal(BigDecimal value, int scale) {
		return value.setScale(scale, RoundingMode.UNNECESSARY).toPlainString().replace(DOT, DECIMAL_COMMA);
	}

}
