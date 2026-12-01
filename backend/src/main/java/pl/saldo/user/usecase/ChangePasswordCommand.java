package pl.saldo.user.usecase;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import pl.saldo.shared.security.PasswordPolicy;
import pl.saldo.shared.security.StrongPassword;
import pl.saldo.shared.validation.MaxUtf8Bytes;

// Passwords are never trimmed: spaces are part of the password, as at registration and login.
public record ChangePasswordCommand(
		// No strength rules here: this is a check of an existing password, limited only like at login.
		@NotBlank(message = "Obecne hasło jest wymagane")
		@Size(max = PasswordPolicy.MAX_LENGTH, message = "Obecne hasło może mieć maksymalnie 64 znaki")
		@MaxUtf8Bytes(value = PasswordPolicy.BCRYPT_MAX_BYTES, message = PasswordPolicy.TOO_MANY_BYTES_MESSAGE)
		String currentPassword,

		@NotBlank(message = "Nowe hasło jest wymagane")
		@StrongPassword
		String newPassword) {

	// The default record toString would print both passwords; the command must never leak into logs.
	@Override
	public String toString() {
		return "ChangePasswordCommand[currentPassword=***, newPassword=***]";
	}

}
