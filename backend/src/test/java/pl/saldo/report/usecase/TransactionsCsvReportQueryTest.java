package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import pl.saldo.report.domain.InvalidReportQueryException;
import pl.saldo.shared.error.ApiFieldError;

class TransactionsCsvReportQueryTest {

	private static final YearMonth CURRENT_MONTH = YearMonth.of(2026, 11);

	@Test
	void shouldUseWholeCurrentMonthWhenNoDatesAreGiven() {
		TransactionsCsvReportQuery.DateRange range = new TransactionsCsvReportQuery(null, null)
				.resolveRange(CURRENT_MONTH);

		assertThat(range).isEqualTo(new TransactionsCsvReportQuery.DateRange(
				LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
	}

	@Test
	void shouldUseGivenRangeAsInclusive() {
		TransactionsCsvReportQuery.DateRange range = new TransactionsCsvReportQuery("2026-10-15", "2026-10-15")
				.resolveRange(CURRENT_MONTH);

		assertThat(range).isEqualTo(new TransactionsCsvReportQuery.DateRange(
				LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 15)));
	}

	@Test
	void shouldAcceptBoundaryDates() {
		TransactionsCsvReportQuery.DateRange range = new TransactionsCsvReportQuery("1900-01-01", "2100-12-31")
				.resolveRange(CURRENT_MONTH);

		assertThat(range).isEqualTo(new TransactionsCsvReportQuery.DateRange(
				LocalDate.of(1900, 1, 1), LocalDate.of(2100, 12, 31)));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', nullValues = "null", value = {
			"2026-01-01 | null       | dateTo",
			"null       | 2026-01-31 | dateFrom"
	})
	void shouldReportMissingDateWhenOnlyOneIsGiven(String dateFrom, String dateTo, String field) {
		assertFields(new TransactionsCsvReportQuery(dateFrom, dateTo), field);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"abc        | 2026-01-31 | dateFrom",
			"2026-01-01 | 31.01.2026 | dateTo",
			"1899-12-31 | 2026-01-31 | dateFrom",
			"2026-01-01 | 2101-01-01 | dateTo"
	})
	void shouldReportMalformedAndOutOfRangeDates(String dateFrom, String dateTo, String field) {
		assertFields(new TransactionsCsvReportQuery(dateFrom, dateTo), field);
	}

	@Test
	void shouldReportDateFromAfterDateTo() {
		assertFields(new TransactionsCsvReportQuery("2026-02-01", "2026-01-31"), "dateFrom");
	}

	@Test
	void shouldReportAllErrorsAtOnce() {
		assertFields(new TransactionsCsvReportQuery("abc", "xyz"), "dateFrom", "dateTo");
	}

	private static void assertFields(TransactionsCsvReportQuery query, String... fields) {
		assertThatThrownBy(() -> query.resolveRange(CURRENT_MONTH))
				.isInstanceOfSatisfying(InvalidReportQueryException.class,
						ex -> assertThat(ex.getFieldErrors()).extracting(ApiFieldError::field).containsExactly(fields));
	}

}
