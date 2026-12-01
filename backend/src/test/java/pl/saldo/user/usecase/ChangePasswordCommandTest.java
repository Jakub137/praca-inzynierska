package pl.saldo.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import pl.saldo.shared.security.PasswordPolicy;

class ChangePasswordCommandTest {

	private static final String CURRENT = "Stare!Haslo1";
	private static final String NEW = "Nowe!Haslo2";
	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void shouldAcceptValidPasswords() {
		assertThat(validate(CURRENT, NEW)).isEmpty();
	}

	@Test
	void shouldReportEveryBrokenStrengthRuleOfNewPassword() {
		Set<ConstraintViolation<ChangePasswordCommand>> violations = validate(CURRENT, "abc");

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
	void shouldRejectNewPasswordOverBcryptByteLimit() {
		assertThat(validate(CURRENT, "Ą1!" + "ą".repeat(40))).extracting(ConstraintViolation::getMessage)
				.containsExactly(PasswordPolicy.TOO_MANY_BYTES_MESSAGE);
	}

	@Test
	void shouldRejectMissingPasswords() {
		assertThat(validate(null, null)).extracting(ConstraintViolation::getMessage)
				.containsExactlyInAnyOrder("Obecne hasło jest wymagane", "Nowe hasło jest wymagane");
	}

	@Test
	void shouldNotApplyStrengthRulesToCurrentPassword() {
		assertThat(validate("abc", NEW)).isEmpty();
	}

	@Test
	void shouldLimitLengthOfCurrentPassword() {
		assertThat(validate("a".repeat(PasswordPolicy.MAX_LENGTH + 1), NEW))
				.extracting(ConstraintViolation::getMessage)
				.containsExactly("Obecne hasło może mieć maksymalnie 64 znaki");
	}

	@Test
	void shouldHideBothPasswordsInToString() {
		assertThat(new ChangePasswordCommand(CURRENT, NEW))
				.hasToString("ChangePasswordCommand[currentPassword=***, newPassword=***]");
	}

	private static Set<ConstraintViolation<ChangePasswordCommand>> validate(String currentPassword, String newPassword) {
		return VALIDATOR.validate(new ChangePasswordCommand(currentPassword, newPassword));
	}

}
