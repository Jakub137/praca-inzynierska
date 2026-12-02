package pl.saldo.digest.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import pl.saldo.TestcontainersConfiguration;

// The property is set explicitly, so a local .env with DIGEST_ENABLED=true cannot change the result.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = "app.digest.enabled=false")
class WeeklyDigestDisabledIntegrationTest {

	private final ApplicationContext context;

	@Autowired
	WeeklyDigestDisabledIntegrationTest(ApplicationContext context) {
		this.context = context;
	}

	@Test
	void shouldNotRegisterTheSchedulerWhenDigestIsDisabled() {
		assertThat(context.getBeanNamesForType(WeeklyDigestScheduler.class)).isEmpty();
	}

}
