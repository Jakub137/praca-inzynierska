package pl.saldo.auth.usecase;

import java.util.UUID;

// Carries the plain token from the database transaction to the e-mail; it exists only in memory.
public record PasswordResetNotice(UUID userId, String email, String firstName, String token) {

	// The default record toString would print the address and the token; the notice must never leak into logs.
	@Override
	public String toString() {
		return "PasswordResetNotice[userId=" + userId + ", email=***, firstName=***, token=***]";
	}

}
