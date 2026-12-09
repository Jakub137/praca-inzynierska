package pl.saldo.auth.domain;

import java.util.List;

import pl.saldo.shared.error.ApiFieldError;

// One exception and one message for every reason (unknown, expired, used token, deleted account), so the answer
// reveals nothing about the account.
public class InvalidPasswordResetTokenException extends RuntimeException {

	public static final String MESSAGE = "Link do resetu hasła jest nieprawidłowy lub wygasł. Poproś o nowy link.";

	private final List<ApiFieldError> fieldErrors;

	public InvalidPasswordResetTokenException() {
		super("Invalid password reset token");
		this.fieldErrors = List.of(new ApiFieldError("token", MESSAGE));
	}

	public List<ApiFieldError> getFieldErrors() {
		return fieldErrors;
	}

}
