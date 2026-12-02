package pl.saldo.digest.infrastructure;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import pl.saldo.digest.usecase.SendWeeklyDigestUseCase;
import pl.saldo.shared.config.BusinessTime;

@Component
@ConditionalOnProperty(name = DigestSchedulingConfiguration.ENABLED_PROPERTY, havingValue = "true")
public class WeeklyDigestScheduler {

	private final SendWeeklyDigestUseCase sendWeeklyDigestUseCase;

	public WeeklyDigestScheduler(SendWeeklyDigestUseCase sendWeeklyDigestUseCase) {
		this.sendWeeklyDigestUseCase = sendWeeklyDigestUseCase;
	}

	// The cron comes from app.digest.cron (application.yml default: Monday 08:00). The zone is fixed on purpose:
	// without it the cron runs in the JVM zone, which is UTC in Docker (09:00 or 10:00 in Warsaw).
	@Scheduled(cron = "${app.digest.cron}", zone = BusinessTime.ZONE_ID)
	public void sendDigest() {
		sendWeeklyDigestUseCase.execute();
	}

}
