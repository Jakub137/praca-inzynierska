package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.report.domain.InvalidReportQueryException;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.CategoryExpenseTotal;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.transaction.infrastructure.TypeTotal;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class ExportMonthlyPdfUseCaseTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final LocalDate OCTOBER_START = LocalDate.of(2026, 10, 1);
	private static final LocalDate NOVEMBER_START = LocalDate.of(2026, 11, 1);
	private static final byte[] PDF_BYTES = { 1, 2, 3 };

	@Mock
	private UserRepository userRepository;

	@Mock
	private TransactionRepository transactionRepository;

	@Mock
	private PdfReportGenerator pdfReportGenerator;

	@Test
	void shouldBuildFileNameFromGivenMonthAndReturnGeneratedBytes() {
		givenUser();
		givenTotals("5000.00", List.of(expense(1L, "Żywność", "1200.00")));

		PdfReport report = useCase("2026-11-20T10:00:00Z").execute(USER_ID, new MonthlyReportQuery("2026-10"));

		assertThat(report.fileName()).isEqualTo("raport_2026-10.pdf");
		assertThat(report.content()).isEqualTo(PDF_BYTES);
	}

	// 23:30 UTC on 30 November is already 1 December in Warsaw.
	@Test
	void shouldUseCurrentMonthInWarsawTimeZoneWhenNoMonthIsGiven() {
		givenUser();
		given(transactionRepository.sumAllExpensesByCategory(USER_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)))
				.willReturn(List.of());
		given(transactionRepository.sumByTypeBetween(USER_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)))
				.willReturn(List.of());
		given(pdfReportGenerator.generate(any())).willReturn(PDF_BYTES);

		PdfReport report = useCase("2026-11-30T23:30:00Z").execute(USER_ID, new MonthlyReportQuery(null));

		assertThat(report.fileName()).isEqualTo("raport_2026-12.pdf");
	}

	@Test
	void shouldCalculateTotalsBalanceSavingsRateAndSortedCategoryShares() {
		givenUser();
		givenTotals("5000.00", List.of(expense(2L, "Rozrywka", "300.00"), expense(1L, "Żywność", "1200.00")));

		useCase("2026-11-20T10:00:00Z").execute(USER_ID, new MonthlyReportQuery("2026-10"));

		MonthlyReportData data = capturedData();
		assertThat(data.ownerName()).isEqualTo("Jakub Janiec");
		assertThat(data.month()).isEqualTo(YearMonth.of(2026, 10));
		assertThat(data.income()).isEqualByComparingTo("5000.00");
		assertThat(data.expenses()).isEqualByComparingTo("1500.00");
		assertThat(data.balance()).isEqualByComparingTo("3500.00");
		assertThat(data.savingsRate()).isEqualByComparingTo("70.00");
		assertThat(data.categories()).extracting(MonthlyReportData.CategoryLine::name)
				.containsExactly("Żywność", "Rozrywka");
		assertThat(data.categories()).extracting(MonthlyReportData.CategoryLine::share)
				.usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
				.containsExactly(new BigDecimal("80.00"), new BigDecimal("20.00"));
	}

	@Test
	void shouldLeaveSavingsRateUndefinedWhenThereIsNoIncome() {
		givenUser();
		given(transactionRepository.sumAllExpensesByCategory(USER_ID, OCTOBER_START, NOVEMBER_START))
				.willReturn(List.of(expense(1L, "Żywność", "100.00")));
		given(transactionRepository.sumByTypeBetween(USER_ID, OCTOBER_START, NOVEMBER_START)).willReturn(List.of(
				new TypeTotal(TransactionType.EXPENSE, new BigDecimal("100.00"))));
		given(pdfReportGenerator.generate(any())).willReturn(PDF_BYTES);

		useCase("2026-11-20T10:00:00Z").execute(USER_ID, new MonthlyReportQuery("2026-10"));

		MonthlyReportData data = capturedData();
		assertThat(data.income()).isEqualByComparingTo("0.00");
		assertThat(data.balance()).isEqualByComparingTo("-100.00");
		assertThat(data.savingsRate()).isNull();
	}

	@Test
	void shouldReportNegativeSavingsRateWhenExpensesExceedIncome() {
		givenUser();
		givenTotals("1000.00", List.of(expense(1L, "Żywność", "1500.00")));

		useCase("2026-11-20T10:00:00Z").execute(USER_ID, new MonthlyReportQuery("2026-10"));

		assertThat(capturedData().savingsRate()).isEqualByComparingTo("-50.00");
	}

	@Test
	void shouldQueryTheWholeMonthAsHalfOpenRange() {
		givenUser();
		givenTotals("5000.00", List.of());

		useCase("2026-11-20T10:00:00Z").execute(USER_ID, new MonthlyReportQuery("2026-10"));

		then(transactionRepository).should().sumAllExpensesByCategory(USER_ID, OCTOBER_START, NOVEMBER_START);
		then(transactionRepository).should().sumByTypeBetween(USER_ID, OCTOBER_START, NOVEMBER_START);
	}

	@Test
	void shouldRejectInvalidMonthBeforeAnyQuery() {
		assertThatThrownBy(() -> useCase("2026-11-20T10:00:00Z").execute(USER_ID, new MonthlyReportQuery("abc")))
				.isInstanceOf(InvalidReportQueryException.class);

		then(userRepository).shouldHaveNoInteractions();
		then(transactionRepository).shouldHaveNoInteractions();
		then(pdfReportGenerator).shouldHaveNoInteractions();
	}

	@Test
	void shouldFailAsUnauthenticatedWhenUserNoLongerExists() {
		given(userRepository.findById(USER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> useCase("2026-11-20T10:00:00Z").execute(USER_ID, new MonthlyReportQuery("2026-10")))
				.isInstanceOf(InsufficientAuthenticationException.class);

		then(transactionRepository).shouldHaveNoInteractions();
		then(pdfReportGenerator).shouldHaveNoInteractions();
	}

	private void givenUser() {
		UserEntity user = new UserEntity("jakub@example.com", "stored-hash", "Jakub", "Janiec",
				SupportedCurrency.PLN, Instant.parse("2026-11-01T10:00:00Z"));
		given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));
	}

	// Totals for October 2026 (the month used by most tests).
	private void givenTotals(String income, List<CategoryExpenseTotal> expenses) {
		given(transactionRepository.sumAllExpensesByCategory(USER_ID, OCTOBER_START, NOVEMBER_START))
				.willReturn(expenses);
		given(transactionRepository.sumByTypeBetween(USER_ID, OCTOBER_START, NOVEMBER_START)).willReturn(List.of(
				new TypeTotal(TransactionType.INCOME, new BigDecimal(income))));
		given(pdfReportGenerator.generate(any())).willReturn(PDF_BYTES);
	}

	private MonthlyReportData capturedData() {
		ArgumentCaptor<MonthlyReportData> captor = ArgumentCaptor.forClass(MonthlyReportData.class);
		then(pdfReportGenerator).should().generate(captor.capture());
		return captor.getValue();
	}

	private static CategoryExpenseTotal expense(Long id, String name, String total) {
		return new CategoryExpenseTotal(id, name, new BigDecimal(total));
	}

	private ExportMonthlyPdfUseCase useCase(String instant) {
		return new ExportMonthlyPdfUseCase(userRepository, transactionRepository, pdfReportGenerator,
				Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
	}

}
