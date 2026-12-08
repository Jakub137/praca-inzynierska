package pl.saldo.transaction.domain;

import java.util.List;

public class InvalidTransactionImportException extends RuntimeException {

	private final List<ImportRowError> rowErrors;

	public InvalidTransactionImportException(List<ImportRowError> rowErrors) {
		super("Invalid CSV import: " + rowErrors.size() + " error(s)");
		this.rowErrors = List.copyOf(rowErrors);
	}

	public List<ImportRowError> getRowErrors() {
		return rowErrors;
	}

}
