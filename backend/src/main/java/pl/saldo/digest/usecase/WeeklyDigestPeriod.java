package pl.saldo.digest.usecase;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

// A half-open range [start, endExclusive): Monday 00:00 up to the next Monday 00:00, like the month ranges in T-053.
record WeeklyDigestPeriod(LocalDate start, LocalDate endExclusive) {

	// The last full Monday-Sunday week before the week that contains "today" (a business-zone date).
	static WeeklyDigestPeriod previousWeek(LocalDate today) {
		LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		return new WeeklyDigestPeriod(thisMonday.minusWeeks(1), thisMonday);
	}

	LocalDate lastDay() {
		return endExclusive.minusDays(1);
	}

}
