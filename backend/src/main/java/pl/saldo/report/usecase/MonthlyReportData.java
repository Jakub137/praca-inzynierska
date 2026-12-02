package pl.saldo.report.usecase;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

// savingsRate is a percentage of income and is null when the month has no income (the rate is then undefined).
public record MonthlyReportData(
		String ownerName,
		YearMonth month,
		BigDecimal income,
		BigDecimal expenses,
		BigDecimal balance,
		BigDecimal savingsRate,
		List<CategoryLine> categories) {

	public MonthlyReportData {
		categories = List.copyOf(categories);
	}

	// share is the percentage of the month's total expenses.
	public record CategoryLine(String name, BigDecimal amount, BigDecimal share) {

	}

}
