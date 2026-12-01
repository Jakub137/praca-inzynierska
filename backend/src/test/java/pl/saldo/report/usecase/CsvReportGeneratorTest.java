package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;

import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class CsvReportGeneratorTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final LocalDate START = LocalDate.of(2026, 11, 1);
	private static final LocalDate END = LocalDate.of(2026, 12, 1);
	private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
	// Escape, not the literal character: an invisible BOM is easily lost when copying.
	private static final String BOM = "\uFEFF";
	private static final String HEADER =
			"Date;Type;Category;Description;Original Amount;Currency;Exchange Rate;Amount PLN\r\n";

	@Mock
	private TransactionRepository transactionRepository;

	private CsvReportGenerator generator;

	@BeforeEach
	void setUp() {
		generator = new CsvReportGenerator(transactionRepository);
	}

	@Test
	void shouldWriteBomHeaderAndRowWithSemicolonAndDecimalComma() throws IOException {
		givenPage(0, false, transaction(category("Żywność"), "12.05", SupportedCurrency.PLN, "12.05", "1.0000",
				LocalDate.of(2026, 11, 10), "Chleb"));

		byte[] bytes = write();

		assertThat(bytes).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
		assertThat(text(bytes)).isEqualTo(
				BOM + HEADER + "2026-11-10;EXPENSE;Żywność;Chleb;12,05;PLN;1,0000;12,05\r\n");
	}

	@Test
	void shouldWriteForeignCurrencyRowWithOriginalAmountRateAndAmountPln() throws IOException {
		givenPage(0, false, transaction(category("Żywność"), "100.00", SupportedCurrency.EUR, "421.50", "4.2150",
				LocalDate.of(2026, 11, 12), null));

		assertThat(text(write())).isEqualTo(
				BOM + HEADER + "2026-11-12;EXPENSE;Żywność;;100,00;EUR;4,2150;421,50\r\n");
	}

	@Test
	void shouldQuoteDescriptionContainingDelimiterAndQuote() throws IOException {
		givenPage(0, false, transaction(category("Dom"), "10.00", SupportedCurrency.PLN, "10.00", "1.0000",
				LocalDate.of(2026, 11, 3), "a;b \"c\""));

		assertThat(text(write())).isEqualTo(
				BOM + HEADER + "2026-11-03;EXPENSE;Dom;\"a;b \"\"c\"\"\";10,00;PLN;1,0000;10,00\r\n");
	}

	@Test
	void shouldNeutraliseFormulaInDescriptionAndCategoryName() throws IOException {
		givenPage(0, false, transaction(category("@home"), "10.00", SupportedCurrency.PLN, "10.00", "1.0000",
				LocalDate.of(2026, 11, 3), "=1+1"));

		assertThat(text(write())).isEqualTo(
				BOM + HEADER + "2026-11-03;EXPENSE;'@home;'=1+1;10,00;PLN;1,0000;10,00\r\n");
	}

	@Test
	void shouldWriteOnlyBomAndHeaderWhenThereAreNoTransactions() throws IOException {
		givenPage(0, false);

		assertThat(text(write())).isEqualTo(BOM + HEADER);
	}

	// Strict stubs fail the test when the second page is never requested.
	@Test
	void shouldReadNextPageWhileSliceHasNext() throws IOException {
		CategoryEntity category = category("Dom");
		givenPage(0, true, transaction(category, "1.00", SupportedCurrency.PLN, "1.00", "1.0000",
				LocalDate.of(2026, 11, 1), "first"));
		givenPage(1, false, transaction(category, "2.00", SupportedCurrency.PLN, "2.00", "1.0000",
				LocalDate.of(2026, 11, 2), "second"));

		assertThat(text(write())).isEqualTo(BOM + HEADER
				+ "2026-11-01;EXPENSE;Dom;first;1,00;PLN;1,0000;1,00\r\n"
				+ "2026-11-02;EXPENSE;Dom;second;2,00;PLN;1,0000;2,00\r\n");
	}

	@Test
	void shouldRethrowRepositoryFailure() {
		given(transactionRepository
				.findByUserIdAndTransactionDateGreaterThanEqualAndTransactionDateLessThanOrderByTransactionDateAscIdAsc(
						USER_ID, START, END, PageRequest.of(0, CsvReportGenerator.PAGE_SIZE)))
				.willThrow(new IllegalStateException("database unavailable"));

		assertThatThrownBy(() -> generator.write(new ByteArrayOutputStream(), USER_ID, START, END))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("database unavailable");
	}

	private void givenPage(int page, boolean hasNext, TransactionEntity... rows) {
		Pageable pageable = PageRequest.of(page, CsvReportGenerator.PAGE_SIZE);
		given(transactionRepository
				.findByUserIdAndTransactionDateGreaterThanEqualAndTransactionDateLessThanOrderByTransactionDateAscIdAsc(
						USER_ID, START, END, pageable))
				.willReturn(new SliceImpl<>(List.of(rows), pageable, hasNext));
	}

	private byte[] write() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		generator.write(out, USER_ID, START, END);
		return out.toByteArray();
	}

	private static String text(byte[] bytes) {
		return new String(bytes, StandardCharsets.UTF_8);
	}

	private static CategoryEntity category(String name) {
		return new CategoryEntity(USER_ID, name, null, TransactionType.EXPENSE);
	}

	private static TransactionEntity transaction(CategoryEntity category, String amount, SupportedCurrency currency,
			String amountPln, String rate, LocalDate date, String description) {
		return new TransactionEntity(USER_ID, category, new BigDecimal(amount), currency, new BigDecimal(amountPln),
				new BigDecimal(rate), date, description, TransactionType.EXPENSE, NOW);
	}

}
