package pl.saldo.report.usecase;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

import pl.saldo.report.domain.InvalidReportQueryException;
import pl.saldo.shared.error.ApiFieldError;

// month arrives as text: with a YearMonth parameter a malformed value would be rejected by Spring before this check,
// and the response would have no fieldErrors.
public record MonthlyReportQuery(String month) {

	private static final String MONTH_FIELD = "month";
	private static final YearMonth MIN_MONTH = YearMonth.of(1900, 1);
	private static final YearMonth MAX_MONTH = YearMonth.of(2100, 12);

	// No value means the current month (the caller passes it, read once from the business-zone clock).
	public YearMonth resolveMonth(YearMonth currentMonth) {
		if (month == null) {
			return currentMonth;
		}
		YearMonth parsed = parse();
		if (parsed.isBefore(MIN_MONTH) || parsed.isAfter(MAX_MONTH)) {
			throw invalid("Miesiąc musi mieścić się w przedziale od " + MIN_MONTH + " do " + MAX_MONTH);
		}
		return parsed;
	}

	private YearMonth parse() {
		try {
			return YearMonth.parse(month);
		}
		catch (DateTimeParseException ex) {
			throw invalid("Miesiąc musi być w formacie RRRR-MM");
		}
	}

	private static InvalidReportQueryException invalid(String message) {
		return new InvalidReportQueryException(List.of(new ApiFieldError(MONTH_FIELD, message)));
	}

}
