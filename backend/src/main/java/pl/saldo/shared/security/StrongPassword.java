package pl.saldo.shared.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pl.saldo.shared.validation.MaxUtf8Bytes;

// Single definition of the password strength rules for every place that sets a password. There is deliberately no
// @ReportAsSingleViolation: each broken rule keeps its own message. Null is accepted here, so add @NotBlank.
@Documented
@Constraint(validatedBy = {})
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
@Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_LENGTH, message = PasswordPolicy.LENGTH_MESSAGE)
@Pattern(regexp = PasswordPolicy.DIGIT_REGEX, message = PasswordPolicy.DIGIT_MESSAGE)
@Pattern(regexp = PasswordPolicy.UPPERCASE_REGEX, message = PasswordPolicy.UPPERCASE_MESSAGE)
@Pattern(regexp = PasswordPolicy.SPECIAL_REGEX, message = PasswordPolicy.SPECIAL_MESSAGE)
@MaxUtf8Bytes(value = PasswordPolicy.BCRYPT_MAX_BYTES, message = PasswordPolicy.TOO_MANY_BYTES_MESSAGE)
public @interface StrongPassword {

	// Required by the specification; never shown, because the composing constraints report their own messages.
	String message() default "Hasło nie spełnia wymagań";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
