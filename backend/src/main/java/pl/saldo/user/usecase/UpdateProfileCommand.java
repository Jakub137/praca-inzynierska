package pl.saldo.user.usecase;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pl.saldo.currency.domain.SupportedCurrency;

public record UpdateProfileCommand(
		@NotBlank(message = "Imię jest wymagane")
		@Size(max = MAX_NAME_LENGTH, message = "Imię może mieć maksymalnie 60 znaków")
		String firstName,

		@NotBlank(message = "Nazwisko jest wymagane")
		@Size(max = MAX_NAME_LENGTH, message = "Nazwisko może mieć maksymalnie 60 znaków")
		String lastName,

		@NotNull(message = "Waluta domyślna jest wymagana")
		SupportedCurrency defaultCurrency) {

	// Equals VARCHAR(60) in V1 and maxLength on the frontend input.
	static final int MAX_NAME_LENGTH = 60;

	// Trimmed before Bean Validation runs, so the length limit applies to the stored value.
	public UpdateProfileCommand {
		firstName = firstName == null ? null : firstName.trim();
		lastName = lastName == null ? null : lastName.trim();
	}

}
