package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.YearMonth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import pl.saldo.report.domain.InvalidReportQueryException;
import pl.saldo.shared.error.ApiFieldError;

class MonthlyReportQueryTest {

	private static final YearMonth CURRENT = YearMonth.of(2026, 11);

	@Test
	void shouldReturnCurrentMonthWhenMonthIsMissing() {
		assertThat(new MonthlyReportQuery(null).resolveMonth(CURRENT)).isEqualTo(CURRENT);
	}

	@Test
	void shouldParseGivenMonth() {
		assertThat(new MonthlyReportQuery("2026-10").resolveMonth(CURRENT)).isEqualTo(YearMonth.of(2026, 10));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1900-01", "2100-12" })
	void shouldAcceptBoundaryMonths(String month) {
		assertThat(new MonthlyReportQuery(month).resolveMonth(CURRENT)).isEqualTo(YearMonth.parse(month));
	}

	@ParameterizedTest
	@ValueSource(strings = { "abc", "2026-13", "2026-1", "", "1899-12", "2101-01", "+12026-01" })
	void shouldRejectInvalidMonthWithFieldError(String month) {
		assertThatThrownBy(() -> new MonthlyReportQuery(month).resolveMonth(CURRENT))
				.isInstanceOfSatisfying(InvalidReportQueryException.class, ex -> assertThat(ex.getFieldErrors())
						.extracting(ApiFieldError::field).containsExactly("month"));
	}

}
