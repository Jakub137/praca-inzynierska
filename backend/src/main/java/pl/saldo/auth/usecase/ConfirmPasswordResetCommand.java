package pl.saldo.auth.usecase;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import pl.saldo.auth.domain.InvalidPasswordResetTokenException;
import pl.saldo.auth.domain.PasswordResetTokens;
import pl.saldo.shared.security.StrongPassword;

// Passwords are never trimmed: spaces are part of the password, as at registration and login.
public record ConfirmPasswordResetCommand(
		@NotBlank(message = InvalidPasswordResetTokenException.MESSAGE)
		@Size(max = PasswordResetTokens.MAX_LENGTH, message = InvalidPasswordResetTokenException.MESSAGE)
		String token,

		@NotBlank(message = "Nowe hasło jest wymagane")
		@StrongPassword
		String newPassword) {

	// The default record toString would print the token and the password; the command must never leak into logs.
	@Override
	public String toString() {
		return "ConfirmPasswordResetCommand[token=***, newPassword=***]";
	}

}
