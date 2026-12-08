package pl.saldo.transaction.usecase;

import java.math.BigDecimal;
import java.time.LocalDate;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.transaction.domain.TransactionType;

record TransactionCsvRow(
		int number,
		LocalDate date,
		TransactionType type,
		String categoryName,
		String description,
		BigDecimal amount,
		SupportedCurrency currency) {
}
