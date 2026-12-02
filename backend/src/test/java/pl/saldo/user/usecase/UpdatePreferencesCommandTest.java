package pl.saldo.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import pl.saldo.user.domain.Theme;

class UpdatePreferencesCommandTest {

	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void shouldAcceptEveryTheme() {
		for (Theme theme : Theme.values()) {
			Set<ConstraintViolation<UpdatePreferencesCommand>> violations =
					VALIDATOR.validate(new UpdatePreferencesCommand(true, true, false, theme));

			assertThat(violations).isEmpty();
		}
	}

	@Test
	void shouldAcceptFalseValues() {
		Set<ConstraintViolation<UpdatePreferencesCommand>> violations =
				VALIDATOR.validate(new UpdatePreferencesCommand(false, false, false, Theme.DARK));

		assertThat(violations).isEmpty();
	}

	@Test
	void shouldRejectMissingFields() {
		Set<ConstraintViolation<UpdatePreferencesCommand>> violations =
				VALIDATOR.validate(new UpdatePreferencesCommand(null, null, null, null));

		assertThat(violations).extracting(ConstraintViolation::getMessage)
				.containsExactlyInAnyOrder(
						"Ustawienie alertów budżetowych jest wymagane",
						"Ustawienie podpowiedzi AI jest wymagane",
						"Ustawienie tygodniowego podsumowania e-mail jest wymagane",
						"Motyw jest wymagany");
	}

}
