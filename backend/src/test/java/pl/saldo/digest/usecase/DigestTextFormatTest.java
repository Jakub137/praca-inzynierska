package pl.saldo.digest.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class DigestTextFormatTest {

	@Test
	void shouldFormatPeriodWithBothEndsIncluded() {
		WeeklyDigestPeriod period = new WeeklyDigestPeriod(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 30));

		assertThat(DigestTextFormat.period(period)).isEqualTo("23.11.2026 - 29.11.2026");
	}

}
