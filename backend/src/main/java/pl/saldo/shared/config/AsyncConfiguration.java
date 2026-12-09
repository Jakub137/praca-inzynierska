package pl.saldo.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

// Switches @Async on and nothing else. No Executor bean is defined here: a custom one would make Spring Boot drop the
// auto-configured applicationTaskExecutor, which Spring MVC needs for streaming responses (CSV export).
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AsyncConfiguration {

}
