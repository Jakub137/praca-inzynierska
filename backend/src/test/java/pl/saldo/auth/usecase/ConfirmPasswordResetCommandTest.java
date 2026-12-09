package pl.saldo.auth.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import pl.saldo.auth.domain.InvalidPasswordResetTokenException;
import pl.saldo.auth.domain.PasswordResetTokens;
import pl.saldo.shared.security.PasswordPolicy;

class ConfirmPasswordResetCommandTest {

	private static final String TOKEN = "t".repeat(43);
	private static final String PASSWORD = "Nowe!Haslo2";
	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void shouldAcceptValidTokenAndPassword() {
		assertThat(validate(TOKEN, PASSWORD)).isEmpty();
	}

	@Test
	void shouldRejectBlankTokenWithGenericMessage() {
		assertThat(validate("  ", PASSWORD)).extracting(ConstraintViolation::getMessage)
				.containsExactly(InvalidPasswordResetTokenException.MESSAGE);
	}

	@Test
	void shouldRejectTokenLongerThanLimit() {
		assertThat(validate("t".repeat(PasswordResetTokens.MAX_LENGTH + 1), PASSWORD))
				.extracting(ConstraintViolation::getMessage)
				.containsExactly(InvalidPasswordResetTokenException.MESSAGE);
	}

	@Test
	void shouldReportEveryBrokenStrengthRuleOfNewPassword() {
		Set<ConstraintViolation<ConfirmPasswordResetCommand>> violations = validate(TOKEN, "abc");

		assertThat(violations).allSatisfy(violation ->
				assertThat(violation.getPropertyPath()).hasToString("newPassword"));
		assertThat(violations).extracting(ConstraintViolation::getMessage)
				.containsExactlyInAnyOrder(
						PasswordPolicy.LENGTH_MESSAGE,
						PasswordPolicy.DIGIT_MESSAGE,
						PasswordPolicy.UPPERCASE_MESSAGE,
						PasswordPolicy.SPECIAL_MESSAGE);
	}

	@Test
	void shouldRejectMissingTokenAndPassword() {
		assertThat(validate(null, null)).extracting(ConstraintViolation::getMessage)
				.containsExactlyInAnyOrder(InvalidPasswordResetTokenException.MESSAGE, "Nowe hasło jest wymagane");
	}

	@Test
	void shouldHideTokenAndPasswordInToString() {
		assertThat(new ConfirmPasswordResetCommand(TOKEN, PASSWORD))
				.hasToString("ConfirmPasswordResetCommand[token=***, newPassword=***]");
	}

	private static Set<ConstraintViolation<ConfirmPasswordResetCommand>> validate(String token, String newPassword) {
		return VALIDATOR.validate(new ConfirmPasswordResetCommand(token, newPassword));
	}

}
