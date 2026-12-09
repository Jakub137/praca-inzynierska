package pl.saldo.auth.api;

public record PasswordResetRequestResponse(String message) {

	public static final String ACCEPTED_MESSAGE =
			"Jeżeli podany adres e-mail znajduje się w naszej bazie, wysłano link do resetowania hasła.";

	public static PasswordResetRequestResponse accepted() {
		return new PasswordResetRequestResponse(ACCEPTED_MESSAGE);
	}

}
