package pl.saldo.auth.usecase;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RequestPasswordResetCommand(
		@NotBlank(message = "Adres e-mail jest wymagany")
		@Email(message = "Podaj poprawny adres e-mail, np. jan@example.com")
		@Size(max = 150, message = "Adres e-mail może mieć maksymalnie 150 znaków")
		String email) {

	// Trimmed before validation: @Email rejects surrounding spaces, and the account lookup must not depend on them.
	public RequestPasswordResetCommand {
		email = email == null ? null : email.trim();
	}

	// The default record toString would print the address; the command must never leak into logs.
	@Override
	public String toString() {
		return "RequestPasswordResetCommand[email=***]";
	}

}
