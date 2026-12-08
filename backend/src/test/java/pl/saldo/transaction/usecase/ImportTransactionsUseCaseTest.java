package pl.saldo.transaction.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.category.infrastructure.CategoryRepository;
import pl.saldo.currency.domain.ExchangeRateProvider;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.transaction.api.ImportResultResponse;
import pl.saldo.transaction.domain.InvalidTransactionImportException;
import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.domain.TransactionType;

@ExtendWith(MockitoExtension.class)
class ImportTransactionsUseCaseTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final LocalDate DATE = LocalDate.of(2026, 11, 14);
	private static final String HEADER = "Date;Type;Category;Description;Original Amount;Currency\r\n";

	@Mock
	private CategoryRepository categoryRepository;

	@Mock
	private ExchangeRateProvider exchangeRateProvider;

	@Mock
	private ImportedTransactionsWriter writer;

	@Captor
	private ArgumentCaptor<List<TransactionEntity>> saved;

	private ImportTransactionsUseCase useCase;

	@BeforeEach
	void setUp() {
		useCase = new ImportTransactionsUseCase(new TransactionCsvParser(), categoryRepository,
				new PlnConversion(exchangeRateProvider), writer,
				Clock.fixed(Instant.parse("2026-11-17T10:00:00Z"), ZoneOffset.UTC));
	}

	@Test
	void shouldConvertForeignRowsAndFetchEachRateOnce() {
		givenCategories();
		given(exchangeRateProvider.getRate(SupportedCurrency.EUR, DATE)).willReturn(new BigDecimal("4.3000"));

		int count = importCsv("2026-11-14;EXPENSE;transport;A;10,00;EUR\r\n"
				+ "2026-11-14;EXPENSE;Transport;B;2,50;EUR\r\n").importedCount();

		assertThat(count).isEqualTo(2);
		then(exchangeRateProvider).should().getRate(SupportedCurrency.EUR, DATE);
		then(writer).should().write(saved.capture());
		assertThat(saved.getValue()).extracting(TransactionEntity::getAmountPln)
				.containsExactly(new BigDecimal("43.00"), new BigDecimal("10.75"));
		assertThat(saved.getValue()).extracting(transaction -> transaction.getCategory().getName())
				.containsOnly("Transport");
		assertThat(saved.getValue()).extracting(TransactionEntity::getUserId).containsOnly(USER_ID);
	}

	@Test
	void shouldMapUnknownNameAndWrongTypeToOtherCategory() {
		givenCategories();
		given(exchangeRateProvider.getRate(SupportedCurrency.PLN, DATE)).willReturn(BigDecimal.ONE);

		importCsv("2026-11-14;EXPENSE;Nieznana;;1,00;PLN\r\n"
				+ "2026-11-14;INCOME;Transport;;1,00;PLN\r\n");

		then(writer).should().write(saved.capture());
		assertThat(saved.getValue()).extracting(transaction -> transaction.getCategory().getName())
				.containsExactly("Inne wydatki", "Inne przychody");
	}

	@Test
	void shouldSaveNothingAndFetchNoRateWhenAnyRowIsInvalid() {
		assertThatThrownBy(() -> importCsv("2026-11-14;EXPENSE;Transport;;10,00;EUR\r\n"
				+ "zła;EXPENSE;Transport;;1,00;PLN\r\n"))
				.isInstanceOf(InvalidTransactionImportException.class);

		then(exchangeRateProvider).shouldHaveNoInteractions();
		then(writer).shouldHaveNoInteractions();
	}

	@Test
	void shouldReportRowWhoseAmountInPlnExceedsLimit() {
		givenCategories();
		given(exchangeRateProvider.getRate(SupportedCurrency.EUR, DATE)).willReturn(new BigDecimal("4.3000"));

		assertThatThrownBy(() -> importCsv("2026-11-14;EXPENSE;Transport;;9999999999,00;EUR\r\n"))
				.isInstanceOfSatisfying(InvalidTransactionImportException.class,
						ex -> assertThat(ex.getRowErrors()).singleElement()
								.satisfies(error -> assertThat(error.row()).isEqualTo(2)));

		then(writer).shouldHaveNoInteractions();
	}

	private ImportResultResponse importCsv(String rows) {
		return useCase.execute(USER_ID, (HEADER + rows).getBytes(StandardCharsets.UTF_8));
	}

	private void givenCategories() {
		given(categoryRepository.findAllByUserIdOrIsDefaultTrue(USER_ID, Sort.unsorted())).willReturn(List.of(
				category("Transport", TransactionType.EXPENSE),
				category("Inne wydatki", TransactionType.EXPENSE),
				category("Inne przychody", TransactionType.INCOME)));
	}

	private static CategoryEntity category(String name, TransactionType type) {
		return new CategoryEntity(USER_ID, name, "tag", type);
	}

}
