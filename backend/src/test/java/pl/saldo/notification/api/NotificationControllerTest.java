package pl.saldo.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.notification.domain.NotificationType;
import pl.saldo.notification.usecase.GetNotificationsUseCase;
import pl.saldo.shared.config.ClockConfiguration;
import pl.saldo.shared.security.JwtService;
import pl.saldo.shared.security.SecurityConfiguration;
import pl.saldo.shared.security.UserPrincipal;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@WebMvcTest(NotificationController.class)
@Import({ ClockConfiguration.class, SecurityConfiguration.class })
class NotificationControllerTest {

	private static final String NOTIFICATIONS_URI = "/api/v1/notifications";
	private static final String TOKEN = "jwt-value";
	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private GetNotificationsUseCase getNotificationsUseCase;

	@MockitoBean
	private JwtService jwtService;

	@MockitoBean
	private UserRepository userRepository;

	@Test
	void shouldReturn200WithNotifications() {
		authenticate();
		given(getNotificationsUseCase.execute(USER_ID)).willReturn(List.of(new NotificationResponse(
				NotificationType.PAYMENT_DUE, "Nadchodząca płatność", "Netflix – płatność jutro: 43,00 zł", 7L,
				LocalDate.of(2026, 12, 9))));

		MvcTestResult result = mvc.get().uri(NOTIFICATIONS_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.exchange();

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).bodyJson().extractingPath("$[0].type").isEqualTo("PAYMENT_DUE");
		assertThat(result).bodyJson().extractingPath("$[0].title").isEqualTo("Nadchodząca płatność");
		assertThat(result).bodyJson().extractingPath("$[0].message").isEqualTo("Netflix – płatność jutro: 43,00 zł");
		assertThat(result).bodyJson().extractingPath("$[0].relatedId").isEqualTo(7);
		assertThat(result).bodyJson().extractingPath("$[0].date").isEqualTo("2026-12-09");
		assertThat(result).bodyJson().doesNotHavePath("$[0].userId");
	}

	@Test
	void shouldReturn401WithoutToken() {
		MvcTestResult result = mvc.get().uri(NOTIFICATIONS_URI).exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private void authenticate() {
		UserEntity entity = new UserEntity("jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski",
				SupportedCurrency.PLN, Instant.parse("2026-12-08T10:00:00Z"));
		ReflectionTestUtils.setField(entity, "id", USER_ID);
		given(jwtService.extractUserId(TOKEN)).willReturn(USER_ID);
		given(userRepository.findById(USER_ID)).willReturn(Optional.of(entity));
		given(jwtService.isTokenValid(eq(TOKEN), any(UserPrincipal.class))).willReturn(true);
	}

}
