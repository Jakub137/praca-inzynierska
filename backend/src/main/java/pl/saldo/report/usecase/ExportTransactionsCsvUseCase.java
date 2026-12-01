package pl.saldo.report.usecase;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import org.springframework.stereotype.Service;

import pl.saldo.shared.config.BusinessTime;

@Service
public class ExportTransactionsCsvUseCase {

	private static final String FILE_NAME_PREFIX = "saldo_transakcje_";
	private static final String FILE_NAME_SEPARATOR = "_";
	private static final String FILE_NAME_SUFFIX = ".csv";

	private final CsvReportGenerator csvReportGenerator;
	private final Clock clock;

	public ExportTransactionsCsvUseCase(CsvReportGenerator csvReportGenerator, Clock clock) {
		this.csvReportGenerator = csvReportGenerator;
		this.clock = clock;
	}

	public CsvReport execute(UUID userId, TransactionsCsvReportQuery query) {
		TransactionsCsvReportQuery.DateRange range =
				query.resolveRange(YearMonth.now(clock.withZone(BusinessTime.ZONE)));
		// The generator takes a half-open range, so the inclusive dateTo is moved by one day.
		LocalDate endExclusive = range.dateTo().plusDays(1);
		return new CsvReport(
				fileName(range),
				out -> csvReportGenerator.write(out, userId, range.dateFrom(), endExclusive));
	}

	private static String fileName(TransactionsCsvReportQuery.DateRange range) {
		return FILE_NAME_PREFIX + range.dateFrom() + FILE_NAME_SEPARATOR + range.dateTo() + FILE_NAME_SUFFIX;
	}

}
