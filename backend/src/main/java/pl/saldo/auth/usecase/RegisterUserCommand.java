package pl.saldo.auth.usecase;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import pl.saldo.shared.security.StrongPassword;

public record RegisterUserCommand(
		@NotBlank(message = "Imię jest wymagane")
		@Size(max = 60, message = "Imię może mieć maksymalnie 60 znaków")
		String firstName,

		@NotBlank(message = "Nazwisko jest wymagane")
		@Size(max = 60, message = "Nazwisko może mieć maksymalnie 60 znaków")
		String lastName,

		@NotBlank(message = "Adres e-mail jest wymagany")
		@Email(message = "Podaj poprawny adres e-mail, np. jan@example.com")
		@Size(max = 150, message = "Adres e-mail może mieć maksymalnie 150 znaków")
		String email,

		@NotBlank(message = "Hasło jest wymagane")
		@StrongPassword
		String password) {

}
