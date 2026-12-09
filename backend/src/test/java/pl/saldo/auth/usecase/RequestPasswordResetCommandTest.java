package pl.saldo.auth.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

class RequestPasswordResetCommandTest {

	private static final String REQUIRED_MESSAGE = "Adres e-mail jest wymagany";
	private static final String FORMAT_MESSAGE = "Podaj poprawny adres e-mail, np. jan@example.com";
	private static final String TOO_LONG_MESSAGE = "Adres e-mail może mieć maksymalnie 150 znaków";
	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void shouldAcceptValidEmail() {
		assertThat(validate("jan@example.com")).isEmpty();
	}

	@Test
	void shouldTrimSurroundingSpacesBeforeValidation() {
		RequestPasswordResetCommand command = new RequestPasswordResetCommand("  Jan@Example.com  ");

		assertThat(command.email()).isEqualTo("Jan@Example.com");
		assertThat(VALIDATOR.validate(command)).isEmpty();
	}

	@Test
	void shouldRejectBlankEmail() {
		assertThat(validate("   ")).extracting(ConstraintViolation::getMessage).containsExactly(REQUIRED_MESSAGE);
	}

	@Test
	void shouldRejectMissingEmail() {
		assertThat(validate(null)).extracting(ConstraintViolation::getMessage).containsExactly(REQUIRED_MESSAGE);
	}

	@Test
	void shouldRejectEmailWithWrongFormat() {
		assertThat(validate("not-an-email")).extracting(ConstraintViolation::getMessage)
				.containsExactly(FORMAT_MESSAGE);
	}

	@Test
	void shouldRejectEmailLongerThan150Characters() {
		String longEmail = "a".repeat(60) + "@" + "b".repeat(60) + "." + "c".repeat(60) + ".com";

		assertThat(longEmail).hasSizeGreaterThan(150);
		assertThat(validate(longEmail)).extracting(ConstraintViolation::getMessage).contains(TOO_LONG_MESSAGE);
	}

	@Test
	void shouldHideEmailInToString() {
		assertThat(new RequestPasswordResetCommand("jan@example.com"))
				.hasToString("RequestPasswordResetCommand[email=***]");
	}

	private static Set<ConstraintViolation<RequestPasswordResetCommand>> validate(String email) {
		return VALIDATOR.validate(new RequestPasswordResetCommand(email));
	}

}
