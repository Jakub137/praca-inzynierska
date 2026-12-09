package pl.saldo.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordResetTokensTest {

	// Standard SHA-256 test vector for the input "abc".
	private static final String ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

	@Test
	void shouldGenerateUrlSafeTokenOf43Characters() {
		assertThat(PasswordResetTokens.newToken()).matches("[A-Za-z0-9_-]{43}");
	}

	@Test
	void shouldGenerateDifferentTokenEachTime() {
		assertThat(PasswordResetTokens.newToken()).isNotEqualTo(PasswordResetTokens.newToken());
	}

	@Test
	void shouldHashWithSha256AsLowercaseHex() {
		assertThat(PasswordResetTokens.hash("abc")).isEqualTo(ABC_SHA256);
	}

	@Test
	void shouldProduceHashOf64CharactersThatDiffersFromTheToken() {
		String token = PasswordResetTokens.newToken();

		assertThat(PasswordResetTokens.hash(token)).hasSize(64).isNotEqualTo(token);
	}

}
