package pl.saldo.report.usecase;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.infrastructure.TransactionRepository;

@Service
public class CsvReportGenerator {

	static final int PAGE_SIZE = 500;

	private static final Logger log = LoggerFactory.getLogger(CsvReportGenerator.class);

	// Without the BOM Microsoft Excel opens UTF-8 files as ANSI and breaks Polish characters.
	private static final byte[] UTF8_BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };
	// A semicolon is the list separator of Excel with Polish regional settings.
	private static final char DELIMITER = ';';
	private static final String RECORD_SEPARATOR = "\r\n";
	private static final String[] HEADERS = {
			"Date", "Type", "Category", "Description", "Original Amount", "Currency", "Exchange Rate", "Amount PLN"
	};
	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
			.setDelimiter(DELIMITER)
			.setRecordSeparator(RECORD_SEPARATOR)
			.setHeader(HEADERS)
			.get();

	private final TransactionRepository transactionRepository;

	public CsvReportGenerator(TransactionRepository transactionRepository) {
		this.transactionRepository = transactionRepository;
	}

	// The range is half-open: [startDate, endDate). Offset paging is enough here: a transaction added while the file
	// is being written can shift a page by one row, and the file always describes some moment of that period.
	public void write(OutputStream out, UUID userId, LocalDate startDate, LocalDate endDate) throws IOException {
		out.write(UTF8_BOM);
		// Closing the printer flushes it but must not close the response stream: the stream belongs to the container.
		try (CSVPrinter printer = new CSVPrinter(
				new OutputStreamWriter(StreamUtils.nonClosing(out), StandardCharsets.UTF_8), FORMAT)) {
			writeAllPages(printer, userId, startDate, endDate);
		}
		catch (RuntimeException ex) {
			// The headers are already sent, so the client only sees a broken connection. Log the type, never data.
			log.error("Streaming the CSV report failed: {}", ex.getClass().getName());
			throw ex;
		}
	}

	private void writeAllPages(CSVPrinter printer, UUID userId, LocalDate startDate, LocalDate endDate)
			throws IOException {
		int page = 0;
		Slice<TransactionEntity> slice;
		do {
			slice = transactionRepository
					.findByUserIdAndTransactionDateGreaterThanEqualAndTransactionDateLessThanOrderByTransactionDateAscIdAsc(
							userId, startDate, endDate, PageRequest.of(page++, PAGE_SIZE));
			for (TransactionEntity transaction : slice.getContent()) {
				printer.printRecord(toRow(transaction));
			}
			printer.flush();
		} while (slice.hasNext());
	}

	private static List<String> toRow(TransactionEntity transaction) {
		return List.of(
				transaction.getTransactionDate().toString(),
				transaction.getType().name(),
				CsvCellFormatter.text(transaction.getCategory().getName()),
				CsvCellFormatter.text(transaction.getDescription()),
				CsvCellFormatter.money(transaction.getAmount()),
				transaction.getCurrency().name(),
				CsvCellFormatter.rate(transaction.getExchangeRate()),
				CsvCellFormatter.money(transaction.getAmountPln()));
	}

}
