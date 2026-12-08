package pl.saldo.transaction.usecase;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import pl.saldo.category.infrastructure.CategoryRepository;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.transaction.api.ImportResultResponse;
import pl.saldo.transaction.domain.AmountPlnLimitExceededException;
import pl.saldo.transaction.domain.ImportRowError;
import pl.saldo.transaction.domain.InvalidTransactionImportException;
import pl.saldo.transaction.domain.TransactionEntity;

@Service
public class ImportTransactionsUseCase {

	private record RateKey(SupportedCurrency currency, LocalDate date) {
	}

	private final TransactionCsvParser parser;
	private final CategoryRepository categoryRepository;
	private final PlnConversion plnConversion;
	private final ImportedTransactionsWriter writer;
	private final Clock clock;

	public ImportTransactionsUseCase(
			TransactionCsvParser parser,
			CategoryRepository categoryRepository,
			PlnConversion plnConversion,
			ImportedTransactionsWriter writer,
			Clock clock) {
		this.parser = parser;
		this.categoryRepository = categoryRepository;
		this.plnConversion = plnConversion;
		this.writer = writer;
		this.clock = clock;
	}

	// Deliberately not @Transactional: rate lookups may block for seconds and must not hold a database connection.
	// The whole file is validated first, then rates are fetched, and only the writer opens a transaction.
	public ImportResultResponse execute(UUID userId, byte[] content) {
		List<TransactionCsvRow> rows = parser.parse(content);
		ImportCategories categories = ImportCategories.of(
				categoryRepository.findAllByUserIdOrIsDefaultTrue(userId, Sort.unsorted()));
		List<TransactionEntity> transactions = toTransactions(userId, rows, categories, fetchRates(rows));
		writer.write(transactions);
		return new ImportResultResponse(transactions.size());
	}

	private Map<RateKey, BigDecimal> fetchRates(List<TransactionCsvRow> rows) {
		Map<RateKey, BigDecimal> rates = new HashMap<>();
		for (TransactionCsvRow row : rows) {
			rates.computeIfAbsent(new RateKey(row.currency(), row.date()),
					key -> plnConversion.fetchRate(key.currency(), key.date()));
		}
		return rates;
	}

	private List<TransactionEntity> toTransactions(UUID userId, List<TransactionCsvRow> rows,
			ImportCategories categories, Map<RateKey, BigDecimal> rates) {
		Instant now = Instant.now(clock);
		List<TransactionEntity> transactions = new ArrayList<>();
		List<ImportRowError> errors = new ArrayList<>();
		for (TransactionCsvRow row : rows) {
			BigDecimal rate = rates.get(new RateKey(row.currency(), row.date()));
			try {
				transactions.add(new TransactionEntity(
						userId,
						categories.resolve(row.categoryName(), row.type()),
						row.amount(),
						row.currency(),
						plnConversion.toPln(row.amount(), rate),
						rate,
						row.date(),
						row.description(),
						row.type(),
						now));
			}
			catch (AmountPlnLimitExceededException ex) {
				errors.add(new ImportRowError(row.number(), "amount",
						"Kwota po przeliczeniu na PLN przekracza dopuszczalny limit. Wpisz mniejszą kwotę."));
			}
		}
		if (!errors.isEmpty()) {
			throw new InvalidTransactionImportException(errors);
		}
		return transactions;
	}

}
