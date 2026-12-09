package pl.saldo.auth.infrastructure;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@ConfigurationProperties("app.password-reset")
@Validated
public record PasswordResetProperties(@NotBlank String frontendUrl, @NotNull Duration tokenTtl) {

}
