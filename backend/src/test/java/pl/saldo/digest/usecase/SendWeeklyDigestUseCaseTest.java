package pl.saldo.digest.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.test.util.ReflectionTestUtils;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.mail.HtmlEmailSender;
import pl.saldo.transaction.infrastructure.CategoryExpenseTotal;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class SendWeeklyDigestUseCaseTest {

	// A Wednesday, so the previous week is Monday 2026-11-23 to Sunday 2026-11-29.
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC);
	private static final LocalDate WEEK_START = LocalDate.of(2026, 11, 23);
	private static final LocalDate WEEK_END_EXCLUSIVE = LocalDate.of(2026, 11, 30);
	private static final String TEMPLATE = "email/weekly-digest";
	private static final String SUBJECT = "Saldo: podsumowanie tygodnia 23.11.2026 - 29.11.2026";

	@Mock
	private UserRepository userRepository;
	@Mock
	private TransactionRepository transactionRepository;
	@Mock
	private HtmlEmailSender emailSender;
	@Captor
	private ArgumentCaptor<Map<String, Object>> variables;

	private SendWeeklyDigestUseCase useCase;

	@BeforeEach
	void setUp() {
		useCase = new SendWeeklyDigestUseCase(userRepository, transactionRepository, emailSender, CLOCK);
	}

	@Test
	void shouldSendDigestWithTotalAndCategories() {
		UserEntity user = user("Jan", "jan@example.com");
		givenRecipients(user);
		givenExpenses(user, total(1L, "Żywność", "1200.00"), total(2L, "Rozrywka", "300.00"));

		WeeklyDigestResult result = useCase.execute();

		verify(emailSender).send(eq("jan@example.com"), eq(SUBJECT), eq(TEMPLATE), variables.capture());
		assertThat(variables.getValue())
				.containsEntry("firstName", "Jan")
				.containsEntry("period", "23.11.2026 - 29.11.2026")
				.containsEntry("totalExpenses", "1\u00A0500,00\u00A0zł");
		assertThat(categoriesOf(variables.getValue())).containsExactly(
				new DigestCategoryLine("Żywność", "1\u00A0200,00\u00A0zł"),
				new DigestCategoryLine("Rozrywka", "300,00\u00A0zł"));
		assertThat(result).isEqualTo(new WeeklyDigestResult(1, 0, 0));
	}

	@Test
	void shouldKeepThreeLargestCategoriesButSumAllOfThem() {
		UserEntity user = user("Jan", "jan@example.com");
		givenRecipients(user);
		givenExpenses(user, total(1L, "Transport", "100.00"), total(2L, "Żywność", "400.00"),
				total(3L, "Rozrywka", "300.00"), total(4L, "Dom", "200.00"));

		useCase.execute();

		verify(emailSender).send(anyString(), anyString(), anyString(), variables.capture());
		assertThat(variables.getValue()).containsEntry("totalExpenses", "1\u00A0000,00\u00A0zł");
		assertThat(categoriesOf(variables.getValue())).extracting(DigestCategoryLine::name)
				.containsExactly("Żywność", "Rozrywka", "Dom");
	}

	@Test
	void shouldSkipUserWithoutExpensesLastWeek() {
		UserEntity user = user("Jan", "jan@example.com");
		givenRecipients(user);
		givenExpenses(user);

		WeeklyDigestResult result = useCase.execute();

		verifyNoInteractions(emailSender);
		assertThat(result).isEqualTo(new WeeklyDigestResult(0, 1, 0));
	}

	@Test
	void shouldContinueWithNextUserWhenSendingFails() {
		UserEntity first = user("Anna", "first@example.com");
		UserEntity second = user("Jan", "second@example.com");
		givenRecipients(first, second);
		givenExpenses(first, total(1L, "Żywność", "10.00"));
		givenExpenses(second, total(1L, "Żywność", "20.00"));
		willThrow(new MailSendException("SMTP down"))
				.given(emailSender).send(eq("first@example.com"), anyString(), anyString(), anyMap());

		WeeklyDigestResult result = useCase.execute();

		verify(emailSender).send(eq("second@example.com"), anyString(), anyString(), anyMap());
		assertThat(result).isEqualTo(new WeeklyDigestResult(1, 0, 1));
	}

	@Test
	void shouldDoNothingWhenNobodyOptedIn() {
		givenRecipients();

		WeeklyDigestResult result = useCase.execute();

		verifyNoInteractions(transactionRepository, emailSender);
		assertThat(result).isEqualTo(new WeeklyDigestResult(0, 0, 0));
	}

	// 23:30 UTC on Sunday is already Monday 00:30 in Warsaw, so the week that just ended is 30.11-06.12.
	@Test
	void shouldDecideTheWeekByTheWarsawCalendar() {
		Clock sundayNight = Clock.fixed(Instant.parse("2026-12-06T23:30:00Z"), ZoneOffset.UTC);
		SendWeeklyDigestUseCase nightUseCase =
				new SendWeeklyDigestUseCase(userRepository, transactionRepository, emailSender, sundayNight);
		UserEntity user = user("Jan", "jan@example.com");
		givenRecipients(user);
		given(transactionRepository.sumAllExpensesByCategory(
				user.getId(), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7))).willReturn(List.of());

		WeeklyDigestResult result = nightUseCase.execute();

		assertThat(result).isEqualTo(new WeeklyDigestResult(0, 1, 0));
	}

	private void givenRecipients(UserEntity... users) {
		given(userRepository.findByWeeklyEmailDigestEnabledTrueOrderByIdAsc()).willReturn(List.of(users));
	}

	private void givenExpenses(UserEntity user, CategoryExpenseTotal... totals) {
		given(transactionRepository.sumAllExpensesByCategory(user.getId(), WEEK_START, WEEK_END_EXCLUSIVE))
				.willReturn(List.of(totals));
	}

	@SuppressWarnings("unchecked")
	private static List<DigestCategoryLine> categoriesOf(Map<String, Object> templateVariables) {
		return (List<DigestCategoryLine>) templateVariables.get("categories");
	}

	private static CategoryExpenseTotal total(long categoryId, String name, String amount) {
		return new CategoryExpenseTotal(categoryId, name, new BigDecimal(amount));
	}

	private static UserEntity user(String firstName, String email) {
		UserEntity user = new UserEntity(
				email, "hash", firstName, "Kowalski", SupportedCurrency.PLN, Instant.now(CLOCK));
		ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
		return user;
	}

}
