package pl.saldo.transaction.usecase;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.transaction.domain.ImportRowError;
import pl.saldo.transaction.domain.InvalidTransactionImportException;
import pl.saldo.transaction.domain.TransactionType;

// Reads the format written by the CSV export (report module). The round-trip integration test guards both sides.
@Component
public class TransactionCsvParser {

	static final int MAX_ROWS = 1000;

	private static final int HEADER_ROW = 1;
	private static final int MAX_DESCRIPTION_LENGTH = 100;
	private static final String FILE_FIELD = "file";
	private static final List<String> SHORT_HEADER = List.of(
			"Date", "Type", "Category", "Description", "Original Amount", "Currency");
	// "Exchange Rate" and "Amount PLN" are accepted and ignored: both are calculated again.
	private static final List<String> EXPORT_HEADER = List.of(
			"Date", "Type", "Category", "Description", "Original Amount", "Currency", "Exchange Rate", "Amount PLN");
	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
			.setDelimiter(';')
			// Empty lines are kept so that record numbers match spreadsheet row numbers.
			.setIgnoreEmptyLines(false)
			.get();
	private static final Pattern DATE_PATTERN = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
	private static final Pattern AMOUNT_PATTERN = Pattern.compile("\\d{1,10}(,\\d{1,2})?");
	// Same characters as in CsvCellFormatter of the export.
	private static final String FORMULA_TRIGGERS = "=+-@\t\r";
	private static final char FORMULA_GUARD = '\'';
	// Escape, not the literal character: an invisible BOM is easily lost when copying.
	private static final String BYTE_ORDER_MARK = "\uFEFF";

	List<TransactionCsvRow> parse(byte[] content) {
		List<CSVRecord> records = readRecords(decode(content));
		if (records.isEmpty()) {
			throw fileError(HEADER_ROW, "Plik jest pusty. Wybierz plik CSV z transakcjami.");
		}
		int columns = readColumnCount(records.getFirst());
		List<CSVRecord> dataRecords = records.stream()
				.skip(1)
				.filter(record -> !record.stream().allMatch(String::isBlank))
				.toList();
		requireRowCount(dataRecords);

		List<ImportRowError> errors = new ArrayList<>();
		List<TransactionCsvRow> rows = new ArrayList<>();
		for (CSVRecord record : dataRecords) {
			addRow(record, columns, rows, errors);
		}
		if (!errors.isEmpty()) {
			throw new InvalidTransactionImportException(errors);
		}
		return List.copyOf(rows);
	}

	private static String decode(byte[] content) {
		try {
			String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
			if (text.indexOf('\0') >= 0) {
				throw notUtf8();
			}
			return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
		}
		catch (CharacterCodingException ex) {
			throw notUtf8();
		}
	}

	private static List<CSVRecord> readRecords(String text) {
		try (CSVParser parser = CSVParser.parse(text, FORMAT)) {
			return parser.getRecords();
		}
		catch (IOException | UncheckedIOException ex) {
			throw fileError(HEADER_ROW, "Nie można odczytać pliku CSV. Sprawdź, czy każdy cudzysłów jest zamknięty.");
		}
	}

	private static int readColumnCount(CSVRecord header) {
		List<String> names = header.stream().toList();
		if (!names.equals(SHORT_HEADER) && !names.equals(EXPORT_HEADER)) {
			throw fileError(HEADER_ROW, "Nieprawidłowy nagłówek. Pierwszy wiersz musi mieć postać: "
					+ String.join(";", SHORT_HEADER) + " (opcjonalnie dalej: Exchange Rate;Amount PLN).");
		}
		return names.size();
	}

	private static void requireRowCount(List<CSVRecord> dataRecords) {
		if (dataRecords.isEmpty()) {
			throw fileError(HEADER_ROW, "Plik nie zawiera transakcji. Dodaj wiersze pod nagłówkiem.");
		}
		if (dataRecords.size() > MAX_ROWS) {
			int firstExcessRow = (int) dataRecords.get(MAX_ROWS).getRecordNumber();
			throw fileError(firstExcessRow,
					"Plik może zawierać maksymalnie " + MAX_ROWS + " transakcji. Podziel go na mniejsze pliki.");
		}
	}

	private static void addRow(CSVRecord record, int columns, List<TransactionCsvRow> rows,
			List<ImportRowError> errors) {
		int number = (int) record.getRecordNumber();
		if (record.size() != columns) {
			errors.add(new ImportRowError(number, FILE_FIELD, "Nieprawidłowa liczba kolumn (oczekiwano " + columns
					+ "). Rozdziel kolumny średnikiem."));
			return;
		}
		int errorsBefore = errors.size();
		LocalDate date = parseDate(record.get(0));
		if (date == null) {
			errors.add(new ImportRowError(number, "date", "Data musi mieć format RRRR-MM-DD i istnieć w kalendarzu."));
		}
		TransactionType type = findByName(TransactionType.values(), record.get(1));
		if (type == null) {
			errors.add(new ImportRowError(number, "type", "Typ musi mieć wartość INCOME albo EXPENSE."));
		}
		String description = unguard(record.get(3)).trim();
		if (description.length() > MAX_DESCRIPTION_LENGTH) {
			errors.add(new ImportRowError(number, "description", "Opis może mieć maksymalnie 100 znaków."));
		}
		BigDecimal amount = parseAmount(record.get(4));
		if (amount == null) {
			errors.add(new ImportRowError(number, "amount", "Kwota musi być większa od zera, z przecinkiem, "
					+ "maksymalnie 10 cyfr przed przecinkiem i 2 po przecinku (np. 1234,56)."));
		}
		SupportedCurrency currency = findByName(SupportedCurrency.values(), record.get(5));
		if (currency == null) {
			errors.add(new ImportRowError(number, "currency",
					"Waluta musi być jedną z: " + Arrays.toString(SupportedCurrency.values()) + "."));
		}
		if (errors.size() > errorsBefore) {
			return;
		}
		rows.add(new TransactionCsvRow(number, date, type, unguard(record.get(2)).trim(),
				description.isEmpty() ? null : description, amount, currency));
	}

	private static LocalDate parseDate(String value) {
		if (!DATE_PATTERN.matcher(value).matches()) {
			return null;
		}
		try {
			return LocalDate.parse(value);
		}
		catch (DateTimeParseException ex) {
			return null;
		}
	}

	private static BigDecimal parseAmount(String value) {
		if (!AMOUNT_PATTERN.matcher(value).matches()) {
			return null;
		}
		BigDecimal amount = new BigDecimal(value.replace(',', '.')).setScale(2);
		return amount.signum() > 0 ? amount : null;
	}

	private static <E extends Enum<E>> E findByName(E[] values, String name) {
		return Arrays.stream(values)
				.filter(value -> value.name().equals(name))
				.findFirst()
				.orElse(null);
	}

	// Removes the apostrophe that the export puts before a text starting like a spreadsheet formula.
	private static String unguard(String value) {
		boolean guarded = value.length() > 1 && value.charAt(0) == FORMULA_GUARD
				&& FORMULA_TRIGGERS.indexOf(value.charAt(1)) >= 0;
		return guarded ? value.substring(1) : value;
	}

	private static InvalidTransactionImportException notUtf8() {
		return fileError(HEADER_ROW, "Plik musi być zapisany jako CSV w kodowaniu UTF-8.");
	}

	private static InvalidTransactionImportException fileError(int row, String message) {
		return new InvalidTransactionImportException(List.of(new ImportRowError(row, FILE_FIELD, message)));
	}

}
