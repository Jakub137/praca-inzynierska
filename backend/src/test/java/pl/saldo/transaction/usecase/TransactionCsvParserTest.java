package pl.saldo.transaction.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.transaction.domain.ImportRowError;
import pl.saldo.transaction.domain.InvalidTransactionImportException;
import pl.saldo.transaction.domain.TransactionType;

class TransactionCsvParserTest {

	private static final String HEADER = "Date;Type;Category;Description;Original Amount;Currency\r\n";
	private static final String ROW = "2026-11-14;EXPENSE;Transport;Bilety;10,50;EUR\r\n";

	private final TransactionCsvParser parser = new TransactionCsvParser();

	@Test
	void shouldParseShortFormatWithoutBom() {
		List<TransactionCsvRow> rows = parse(HEADER + ROW);

		assertThat(rows).singleElement().satisfies(row -> {
			assertThat(row.number()).isEqualTo(2);
			assertThat(row.date()).isEqualTo(LocalDate.of(2026, 11, 14));
			assertThat(row.type()).isEqualTo(TransactionType.EXPENSE);
			assertThat(row.categoryName()).isEqualTo("Transport");
			assertThat(row.description()).isEqualTo("Bilety");
			assertThat(row.amount()).isEqualByComparingTo("10.50");
			assertThat(row.currency()).isEqualTo(SupportedCurrency.EUR);
		});
	}

	@Test
	void shouldParseExportFormatWithBomAndIgnoreRateAndPln() {
		List<TransactionCsvRow> rows = parse("\uFEFFDate;Type;Category;Description;Original Amount;Currency;"
				+ "Exchange Rate;Amount PLN\r\n2026-11-14;INCOME;Premia;;1000,00;PLN;abc;xyz\r\n");

		assertThat(rows).singleElement().satisfies(row -> {
			assertThat(row.amount()).isEqualByComparingTo("1000.00");
			assertThat(row.description()).isNull();
		});
	}

	@Test
	void shouldRemoveExportApostropheOnlyBeforeFormulaCharacters() {
		List<TransactionCsvRow> rows = parse(HEADER
				+ "2026-11-14;EXPENSE;Transport;'=SUMA(A1);1,00;PLN\r\n"
				+ "2026-11-14;EXPENSE;Transport;'cytat';1,00;PLN\r\n");

		assertThat(rows).extracting(TransactionCsvRow::description).containsExactly("=SUMA(A1)", "'cytat'");
	}

	@Test
	void shouldSkipBlankRowsAndKeepSpreadsheetRowNumbers() {
		List<TransactionCsvRow> rows = parse(HEADER + "\r\n;;;;;\r\n" + ROW);

		assertThat(rows).extracting(TransactionCsvRow::number).containsExactly(4);
	}

	@Test
	void shouldReportEveryInvalidFieldWithRowNumber() {
		List<ImportRowError> errors = errorsOf(HEADER + ROW
				+ "2026-02-30;TRANSFER;Transport;" + "a".repeat(101) + ";10.50;PL\r\n");

		assertThat(errors).extracting(ImportRowError::row).containsOnly(3);
		assertThat(errors).extracting(ImportRowError::field)
				.containsExactly("date", "type", "description", "amount", "currency");
	}

	@Test
	void shouldRejectZeroAndNegativeAmounts() {
		List<ImportRowError> errors = errorsOf(HEADER
				+ "2026-11-14;EXPENSE;Transport;;0,00;PLN\r\n"
				+ "2026-11-14;EXPENSE;Transport;;-5,00;PLN\r\n");

		assertThat(errors).extracting(ImportRowError::field).containsExactly("amount", "amount");
	}

	@Test
	void shouldRejectRowWithWrongColumnCount() {
		List<ImportRowError> errors = errorsOf(HEADER + "2026-11-14;EXPENSE\r\n");

		assertThat(errors).singleElement().satisfies(error -> {
			assertThat(error.row()).isEqualTo(2);
			assertThat(error.field()).isEqualTo("file");
		});
	}

	@Test
	void shouldRejectUnknownHeaderInRowOne() {
		List<ImportRowError> errors = errorsOf("Data,Typ\r\n" + ROW);

		assertThat(errors).singleElement().satisfies(error -> {
			assertThat(error.row()).isEqualTo(1);
			assertThat(error.message()).startsWith("Nieprawidłowy nagłówek");
		});
	}

	@Test
	void shouldRejectEmptyFileAndHeaderOnlyFile() {
		assertThat(errorsOf("")).singleElement()
				.satisfies(error -> assertThat(error.message()).startsWith("Plik jest pusty"));
		assertThat(errorsOf(HEADER)).singleElement()
				.satisfies(error -> assertThat(error.message()).startsWith("Plik nie zawiera transakcji"));
	}

	@Test
	void shouldRejectFileInAnotherEncoding() {
		byte[] content = (HEADER + "2026-11-14;EXPENSE;Odzież;;1,00;PLN\r\n").getBytes(Charset.forName("windows-1250"));

		InvalidTransactionImportException ex = catchThrowableOfType(
				InvalidTransactionImportException.class, () -> parser.parse(content));

		assertThat(ex.getRowErrors()).singleElement()
				.satisfies(error -> assertThat(error.message()).contains("UTF-8"));
	}

	@Test
	void shouldRejectUnclosedQuote() {
		List<ImportRowError> errors = errorsOf(HEADER + "2026-11-14;EXPENSE;Transport;\"abc;1,00;PLN\r\n");

		assertThat(errors).singleElement()
				.satisfies(error -> assertThat(error.message()).startsWith("Nie można odczytać pliku CSV"));
	}

	@Test
	void shouldAcceptThousandRowsAndRejectOneMore() {
		assertThat(parse(HEADER + ROW.repeat(TransactionCsvParser.MAX_ROWS))).hasSize(TransactionCsvParser.MAX_ROWS);
		assertThat(errorsOf(HEADER + ROW.repeat(TransactionCsvParser.MAX_ROWS + 1))).singleElement()
				.satisfies(error -> assertThat(error.row()).isEqualTo(TransactionCsvParser.MAX_ROWS + 2));
	}

	private List<TransactionCsvRow> parse(String content) {
		return parser.parse(content.getBytes(StandardCharsets.UTF_8));
	}

	private List<ImportRowError> errorsOf(String content) {
		InvalidTransactionImportException ex = catchThrowableOfType(
				InvalidTransactionImportException.class, () -> parse(content));
		return ex.getRowErrors();
	}

}
