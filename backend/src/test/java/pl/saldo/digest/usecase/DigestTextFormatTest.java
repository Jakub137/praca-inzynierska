package pl.saldo.digest.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class DigestTextFormatTest {

	@Test
	void shouldFormatMoneyWithPolishSeparatorsAndNoBreakSpaces() {
		assertThat(DigestTextFormat.money(new BigDecimal("1234.50"))).isEqualTo("1\u00A0234,50\u00A0zł");
	}

	@Test
	void shouldFormatZeroWithTwoDecimals() {
		assertThat(DigestTextFormat.money(new BigDecimal("0.00"))).isEqualTo("0,00\u00A0zł");
	}

	@Test
	void shouldFormatPeriodWithBothEndsIncluded() {
		WeeklyDigestPeriod period = new WeeklyDigestPeriod(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 30));

		assertThat(DigestTextFormat.period(period)).isEqualTo("23.11.2026 - 29.11.2026");
	}

}
