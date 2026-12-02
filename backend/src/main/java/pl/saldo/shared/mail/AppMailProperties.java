package pl.saldo.shared.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

@ConfigurationProperties("app.mail")
@Validated
public record AppMailProperties(@NotBlank String from) {

}
