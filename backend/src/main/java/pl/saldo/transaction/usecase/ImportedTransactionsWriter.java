package pl.saldo.transaction.usecase;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.infrastructure.TransactionRepository;

// A separate bean on purpose: @Transactional works through the Spring proxy, which a call inside one class skips.
@Component
public class ImportedTransactionsWriter {

	private final TransactionRepository transactionRepository;

	public ImportedTransactionsWriter(TransactionRepository transactionRepository) {
		this.transactionRepository = transactionRepository;
	}

	@Transactional
	public void write(List<TransactionEntity> transactions) {
		transactionRepository.saveAll(transactions);
	}

}
