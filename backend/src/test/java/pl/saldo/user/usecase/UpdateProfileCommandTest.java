package pl.saldo.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import pl.saldo.currency.domain.SupportedCurrency;

class UpdateProfileCommandTest {

	private static final int MAX_NAME_LENGTH = 60;
	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void shouldTrimNamesOnCreation() {
		UpdateProfileCommand command = new UpdateProfileCommand("  Anna  ", "  Nowak  ", SupportedCurrency.EUR);

		assertThat(command.firstName()).isEqualTo("Anna");
		assertThat(command.lastName()).isEqualTo("Nowak");
	}

	@Test
	void shouldAcceptNamesOfExactlyMaxLengthEvenWithSurroundingSpaces() {
		String name = "ą".repeat(MAX_NAME_LENGTH);

		Set<ConstraintViolation<UpdateProfileCommand>> violations =
				VALIDATOR.validate(new UpdateProfileCommand("  " + name + "  ", "  " + name + "  ", SupportedCurrency.PLN));

		assertThat(violations).isEmpty();
	}

	@Test
	void shouldRejectNamesLongerThanMaxLength() {
		String name = "ą".repeat(MAX_NAME_LENGTH + 1);

		Set<ConstraintViolation<UpdateProfileCommand>> violations =
				VALIDATOR.validate(new UpdateProfileCommand(name, name, SupportedCurrency.PLN));

		assertThat(violations).extracting(ConstraintViolation::getMessage)
				.containsExactlyInAnyOrder(
						"Imię może mieć maksymalnie 60 znaków",
						"Nazwisko może mieć maksymalnie 60 znaków");
	}

	@Test
	void shouldRejectBlankNames() {
		Set<ConstraintViolation<UpdateProfileCommand>> violations =
				VALIDATOR.validate(new UpdateProfileCommand("   ", "", SupportedCurrency.PLN));

		assertThat(violations).extracting(ConstraintViolation::getMessage)
				.containsExactlyInAnyOrder("Imię jest wymagane", "Nazwisko jest wymagane");
	}

	@Test
	void shouldRejectMissingFieldsWithoutThrowingOnTrim() {
		Set<ConstraintViolation<UpdateProfileCommand>> violations =
				VALIDATOR.validate(new UpdateProfileCommand(null, null, null));

		assertThat(violations).extracting(ConstraintViolation::getMessage)
				.containsExactlyInAnyOrder(
						"Imię jest wymagane",
						"Nazwisko jest wymagane",
						"Waluta domyślna jest wymagana");
	}

}
