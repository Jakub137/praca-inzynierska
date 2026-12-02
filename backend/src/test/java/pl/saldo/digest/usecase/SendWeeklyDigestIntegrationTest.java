package pl.saldo.digest.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.category.infrastructure.CategoryRepository;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.digest.infrastructure.WeeklyDigestScheduler;
import pl.saldo.shared.config.BusinessTime;
import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = "app.digest.enabled=true")
@Transactional
class SendWeeklyDigestIntegrationTest {

	private static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");
	// Seeded system category (V2_1) "Rozrywka", shared by all users.
	private static final long SYSTEM_EXPENSE_CATEGORY_ID = 2L;
	private static final String SCRIPT_NAME = "<script>alert(1)</script>";

	// The mail server is a mock: the real JavaMailSender would try to connect to SMTP.
	@MockitoBean
	private JavaMailSender mailSender;

	private final UserRepository userRepository;
	private final CategoryRepository categoryRepository;
	private final TransactionRepository transactionRepository;
	private final WeeklyDigestScheduler scheduler;
	private final Clock clock;

	@Autowired
	SendWeeklyDigestIntegrationTest(UserRepository userRepository, CategoryRepository categoryRepository,
			TransactionRepository transactionRepository, WeeklyDigestScheduler scheduler, Clock clock) {
		this.userRepository = userRepository;
		this.categoryRepository = categoryRepository;
		this.transactionRepository = transactionRepository;
		this.scheduler = scheduler;
		this.clock = clock;
	}

	@Test
	void shouldSendEscapedPolishDigestOnlyToOptedInUserWithExpenses() throws Exception {
		WeeklyDigestPeriod week = previousWeek();
		CategoryEntity entertainment = categoryRepository.findById(SYSTEM_EXPENSE_CATEGORY_ID).orElseThrow();
		UserEntity recipient = saveUser(SCRIPT_NAME, true);
		UserEntity optedOut = saveUser("Ewa", false);
		saveUser("Adam", true);
		CategoryEntity food = saveCategory(recipient, "Żywność");
		saveExpense(recipient, food, "1200.00", week.start());
		saveExpense(recipient, entertainment, "300.00", week.lastDay());
		// Neighbouring days and a user who did not opt in must not appear.
		saveExpense(recipient, food, "777.00", week.start().minusDays(1));
		saveExpense(recipient, food, "888.00", week.endExclusive());
		saveExpense(optedOut, entertainment, "999.00", week.start());
		given(mailSender.createMimeMessage()).willAnswer(invocation -> new MimeMessage((Session) null));

		scheduler.sendDigest();

		ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
		verify(mailSender).send(sent.capture());
		MimeMessage message = sent.getValue();
		assertThat(message.getAllRecipients()).hasSize(1);
		assertThat(message.getAllRecipients()[0].toString()).isEqualTo(recipient.getEmail());
		assertThat(message.getSubject()).isEqualTo("Saldo: podsumowanie tygodnia " + DigestTextFormat.period(week));
		String html = (String) message.getContent();
		assertThat(html).contains("Podsumowanie tygodnia", "&lt;script&gt;alert(1)&lt;/script&gt;",
				"1\u00A0500,00\u00A0zł", "Żywność", "1\u00A0200,00\u00A0zł", "Rozrywka", "300,00\u00A0zł");
		assertThat(html).doesNotContain("<script>", "777,00", "888,00", "999,00");
	}

	@Test
	void shouldNotSendWhenOptedInUserHasNoExpensesLastWeek() {
		WeeklyDigestPeriod week = previousWeek();
		CategoryEntity entertainment = categoryRepository.findById(SYSTEM_EXPENSE_CATEGORY_ID).orElseThrow();
		UserEntity user = saveUser("Jan", true);
		saveExpense(user, entertainment, "50.00", week.endExclusive());

		scheduler.sendDigest();

		verifyNoInteractions(mailSender);
	}

	// The real Clock bean: dates are derived from "today", so the result does not depend on the run date.
	private WeeklyDigestPeriod previousWeek() {
		return WeeklyDigestPeriod.previousWeek(LocalDate.now(clock.withZone(BusinessTime.ZONE)));
	}

	private UserEntity saveUser(String firstName, boolean digestEnabled) {
		UserEntity user = new UserEntity("digest-" + UUID.randomUUID() + "@example.com", "stored-hash", firstName,
				"Kowalski", SupportedCurrency.PLN, NOW);
		user.updatePreferences(true, true, digestEnabled, Theme.LIGHT, NOW);
		return userRepository.saveAndFlush(user);
	}

	private CategoryEntity saveCategory(UserEntity user, String name) {
		return categoryRepository.saveAndFlush(
				new CategoryEntity(user.getId(), name, null, TransactionType.EXPENSE));
	}

	private void saveExpense(UserEntity user, CategoryEntity category, String amountPln, LocalDate date) {
		transactionRepository.saveAndFlush(new TransactionEntity(user.getId(), category, new BigDecimal(amountPln),
				SupportedCurrency.PLN, new BigDecimal(amountPln), new BigDecimal("1.0000"), date, null,
				TransactionType.EXPENSE, NOW));
	}

}
