package pl.saldo.digest.infrastructure;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Scheduling is switched on only when app.digest.enabled=true, so tests and a local run without SMTP schedule nothing.
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = DigestSchedulingConfiguration.ENABLED_PROPERTY, havingValue = "true")
public class DigestSchedulingConfiguration {

	static final String ENABLED_PROPERTY = "app.digest.enabled";

}
