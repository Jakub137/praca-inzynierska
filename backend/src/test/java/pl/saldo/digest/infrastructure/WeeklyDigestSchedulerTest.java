package pl.saldo.digest.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

import pl.saldo.digest.usecase.SendWeeklyDigestUseCase;
import pl.saldo.shared.config.BusinessTime;

@ExtendWith(MockitoExtension.class)
class WeeklyDigestSchedulerTest {

	@Mock
	private SendWeeklyDigestUseCase sendWeeklyDigestUseCase;

	@Test
	void shouldRunTheUseCaseWithoutException() {
		WeeklyDigestScheduler scheduler = new WeeklyDigestScheduler(sendWeeklyDigestUseCase);

		assertThatCode(scheduler::sendDigest).doesNotThrowAnyException();

		verify(sendWeeklyDigestUseCase).execute();
	}

	@Test
	void shouldTakeTheCronFromConfigurationAndFixTheWarsawZone() throws NoSuchMethodException {
		Scheduled scheduled = WeeklyDigestScheduler.class.getMethod("sendDigest").getAnnotation(Scheduled.class);

		assertThat(scheduled.cron()).isEqualTo("${app.digest.cron}");
		assertThat(scheduled.zone()).isEqualTo(BusinessTime.ZONE_ID);
	}

	@Test
	void shouldRunOnMondayAtEightByDefault() throws IOException {
		ZonedDateTime wednesday = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, BusinessTime.ZONE);

		ZonedDateTime next = CronExpression.parse(defaultCron()).next(wednesday);

		assertThat(next).isEqualTo(ZonedDateTime.of(2026, 12, 7, 8, 0, 0, 0, BusinessTime.ZONE));
	}

	// Clocks go forward on Sunday 2027-03-28: the next run is still 08:00 local time on Monday 2027-03-29.
	@Test
	void shouldKeepEightLocalAfterTheClockChange() throws IOException {
		ZonedDateTime mondayBefore = ZonedDateTime.of(2027, 3, 22, 8, 0, 0, 0, BusinessTime.ZONE);

		ZonedDateTime next = CronExpression.parse(defaultCron()).next(mondayBefore);

		assertThat(next).isEqualTo(ZonedDateTime.of(2027, 3, 29, 8, 0, 0, 0, BusinessTime.ZONE));
	}

	// Reads only application.yml, so a local .env with DIGEST_CRON cannot change the result.
	private static String defaultCron() throws IOException {
		MutablePropertySources sources = new MutablePropertySources();
		new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"))
				.forEach(sources::addLast);
		return new PropertySourcesPropertyResolver(sources).getProperty("app.digest.cron");
	}

}
