package pl.saldo.report.domain;

import java.util.List;

import pl.saldo.shared.error.ApiFieldError;

public class InvalidReportQueryException extends RuntimeException {

	private final List<ApiFieldError> fieldErrors;

	public InvalidReportQueryException(List<ApiFieldError> fieldErrors) {
		super("Invalid report query: " + fieldErrors.stream().map(ApiFieldError::field).toList());
		this.fieldErrors = List.copyOf(fieldErrors);
	}

	public List<ApiFieldError> getFieldErrors() {
		return fieldErrors;
	}

}
