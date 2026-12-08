package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

class ReportTextFormatTest {

	@Test
	void shouldFormatPercentWithComma() {
		assertThat(ReportTextFormat.percent(new BigDecimal("70.00"))).isEqualTo("70,00%");
	}

	@Test
	void shouldFormatPeriodAsWholeMonth() {
		assertThat(ReportTextFormat.period(YearMonth.of(2026, 2))).isEqualTo("01.02.2026 - 28.02.2026");
	}

}
