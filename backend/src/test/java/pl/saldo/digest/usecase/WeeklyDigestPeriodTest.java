package pl.saldo.digest.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class WeeklyDigestPeriodTest {

	@Test
	void shouldReturnPreviousWeekForWednesday() {
		WeeklyDigestPeriod period = WeeklyDigestPeriod.previousWeek(LocalDate.of(2026, 12, 2));

		assertThat(period.start()).isEqualTo(LocalDate.of(2026, 11, 23));
		assertThat(period.endExclusive()).isEqualTo(LocalDate.of(2026, 11, 30));
	}

	@Test
	void shouldReturnTheWeekThatJustEndedOnMonday() {
		WeeklyDigestPeriod period = WeeklyDigestPeriod.previousWeek(LocalDate.of(2026, 12, 7));

		assertThat(period.start()).isEqualTo(LocalDate.of(2026, 11, 30));
		assertThat(period.endExclusive()).isEqualTo(LocalDate.of(2026, 12, 7));
	}

	@Test
	void shouldReturnPreviousWeekForSunday() {
		WeeklyDigestPeriod period = WeeklyDigestPeriod.previousWeek(LocalDate.of(2026, 12, 6));

		assertThat(period.start()).isEqualTo(LocalDate.of(2026, 11, 23));
		assertThat(period.endExclusive()).isEqualTo(LocalDate.of(2026, 11, 30));
	}

	@Test
	void shouldCrossTheYearBoundary() {
		WeeklyDigestPeriod period = WeeklyDigestPeriod.previousWeek(LocalDate.of(2027, 1, 1));

		assertThat(period.start()).isEqualTo(LocalDate.of(2026, 12, 21));
		assertThat(period.endExclusive()).isEqualTo(LocalDate.of(2026, 12, 28));
	}

	@Test
	void shouldEndOnSunday() {
		WeeklyDigestPeriod period = WeeklyDigestPeriod.previousWeek(LocalDate.of(2026, 12, 2));

		assertThat(period.lastDay()).isEqualTo(LocalDate.of(2026, 11, 29));
	}

}
