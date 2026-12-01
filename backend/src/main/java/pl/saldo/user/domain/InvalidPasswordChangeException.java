package pl.saldo.user.domain;

import java.util.List;

import pl.saldo.shared.error.ApiFieldError;

public class InvalidPasswordChangeException extends RuntimeException {

	private final List<ApiFieldError> fieldErrors;

	// The exception message names only the fields, never a password value.
	public InvalidPasswordChangeException(List<ApiFieldError> fieldErrors) {
		super("Invalid password change: " + fieldErrors.stream().map(ApiFieldError::field).toList());
		this.fieldErrors = List.copyOf(fieldErrors);
	}

	public List<ApiFieldError> getFieldErrors() {
		return fieldErrors;
	}

}
