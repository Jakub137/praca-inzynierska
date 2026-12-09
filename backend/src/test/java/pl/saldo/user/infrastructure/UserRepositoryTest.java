package pl.saldo.user.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.user.domain.Theme;
import pl.saldo.user.domain.UserEntity;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class UserRepositoryTest {

	private static final String EMAIL = "Jan.Kowalski@Example.com";
	private static final Instant NOW = Instant.parse("2026-11-11T10:15:30Z");
	private static final Instant EXPIRES_AT = Instant.parse("2026-11-11T10:45:30Z");
	private static final String HASH = "a".repeat(64);

	private final UserRepository userRepository;
	private final EntityManager entityManager;

	@Autowired
	UserRepositoryTest(UserRepository userRepository, EntityManager entityManager) {
		this.userRepository = userRepository;
		this.entityManager = entityManager;
	}

	@Test
	void shouldPersistAndReloadAllColumns() {
		UserEntity saved = userRepository.saveAndFlush(newUser(EMAIL));
		entityManager.clear();

		UserEntity loaded = userRepository.findById(saved.getId()).orElseThrow();

		assertThat(loaded.getId()).isNotNull();
		assertThat(loaded.getEmail()).isEqualTo(EMAIL);
		assertThat(loaded.getPasswordHash()).isEqualTo("hash");
		assertThat(loaded.getFirstName()).isEqualTo("Jan");
		assertThat(loaded.getLastName()).isEqualTo("Kowalski");
		assertThat(loaded.getDefaultCurrency()).isEqualTo(SupportedCurrency.PLN);
		assertThat(loaded.getCreatedAt()).isEqualTo(NOW);
		assertThat(loaded.getUpdatedAt()).isEqualTo(NOW);
		assertThat(loaded.isBudgetAlertsEnabled()).isTrue();
		assertThat(loaded.isAiSuggestionsEnabled()).isTrue();
		assertThat(loaded.isWeeklyEmailDigestEnabled()).isFalse();
		assertThat(loaded.getTheme()).isEqualTo(Theme.LIGHT);
	}

	@Test
	void shouldFindByEmailIgnoringCase() {
		userRepository.saveAndFlush(newUser(EMAIL));

		assertThat(userRepository.findByEmailIgnoreCase("jan.kowalski@example.COM")).isPresent();
	}

	@Test
	void shouldReturnEmptyWhenEmailIsUnknown() {
		assertThat(userRepository.findByEmailIgnoreCase("nobody@example.com")).isEmpty();
	}

	@Test
	void shouldReportExistenceIgnoringCase() {
		userRepository.saveAndFlush(newUser(EMAIL));

		assertThat(userRepository.existsByEmailIgnoreCase("JAN.KOWALSKI@example.com")).isTrue();
		assertThat(userRepository.existsByEmailIgnoreCase("nobody@example.com")).isFalse();
	}

	@Test
	void shouldRejectEmailDuplicatedWithDifferentCase() {
		userRepository.saveAndFlush(newUser(EMAIL));
		UserEntity duplicate = newUser(EMAIL.toLowerCase());

		assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// The Java defaults in UserEntity and the SQL defaults in V4 must describe the same values.
	@Test
	void shouldApplyColumnDefaultsToRowInsertedWithoutPreferences() {
		entityManager.createNativeQuery("""
				INSERT INTO users (email, password_hash, first_name, last_name)
				VALUES (:email, 'hash', 'Jan', 'Kowalski')""")
				.setParameter("email", EMAIL)
				.executeUpdate();
		entityManager.clear();

		UserEntity loaded = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow();

		assertThat(loaded.isBudgetAlertsEnabled()).isTrue();
		assertThat(loaded.isAiSuggestionsEnabled()).isTrue();
		assertThat(loaded.isWeeklyEmailDigestEnabled()).isFalse();
		assertThat(loaded.getTheme()).isEqualTo(Theme.LIGHT);
	}

	@Test
	void shouldFindOnlyUsersWithWeeklyDigestEnabled() {
		UserEntity enabled = newUser("enabled@example.com");
		enabled.updatePreferences(true, true, true, Theme.LIGHT, NOW);
		userRepository.saveAndFlush(enabled);
		userRepository.saveAndFlush(newUser("disabled@example.com"));

		assertThat(userRepository.findByWeeklyEmailDigestEnabledTrueOrderByIdAsc())
				.extracting(UserEntity::getEmail)
				.contains("enabled@example.com")
				.doesNotContain("disabled@example.com");
	}

	@Test
	void shouldRejectThemeOutsideAllowedValues() {
		UserEntity saved = userRepository.saveAndFlush(newUser(EMAIL));

		assertThatThrownBy(() -> entityManager.createNativeQuery("UPDATE users SET theme = 'BLUE' WHERE id = :id")
				.setParameter("id", saved.getId())
				.executeUpdate())
				.rootCause().hasMessageContaining("chk_users_theme");
	}

	@Test
	void shouldPersistPasswordResetColumnsAndKeepThemEmptyForNewUser() {
		UserEntity user = newUser(EMAIL);
		assertThat(user.getPasswordResetTokenHash()).isNull();
		assertThat(user.getPasswordResetExpiresAt()).isNull();
		user.startPasswordReset(HASH, EXPIRES_AT, NOW);
		UserEntity saved = userRepository.saveAndFlush(user);
		entityManager.clear();

		UserEntity loaded = userRepository.findById(saved.getId()).orElseThrow();

		assertThat(loaded.getPasswordResetTokenHash()).isEqualTo(HASH);
		assertThat(loaded.getPasswordResetExpiresAt()).isEqualTo(EXPIRES_AT);
	}

	@Test
	void shouldFindForUpdateByEmailIgnoringCase() {
		userRepository.saveAndFlush(newUser(EMAIL));

		assertThat(userRepository.findForUpdateByEmailIgnoreCase("jan.kowalski@example.COM")).isPresent();
		assertThat(userRepository.findForUpdateByEmailIgnoreCase("nobody@example.com")).isEmpty();
	}

	@Test
	void shouldFindForUpdateByTokenHashOnlyWhileTokenIsStored() {
		UserEntity user = newUser(EMAIL);
		user.startPasswordReset(HASH, EXPIRES_AT, NOW);
		userRepository.saveAndFlush(user);

		assertThat(userRepository.findForUpdateByPasswordResetTokenHash(HASH)).isPresent();
		assertThat(userRepository.findForUpdateByPasswordResetTokenHash("b".repeat(64))).isEmpty();

		user.completePasswordReset("new-hash", NOW);
		userRepository.saveAndFlush(user);

		assertThat(userRepository.findForUpdateByPasswordResetTokenHash(HASH)).isEmpty();
	}

	@Test
	void shouldRejectTokenHashUsedByTwoUsers() {
		UserEntity first = newUser(EMAIL);
		first.startPasswordReset(HASH, EXPIRES_AT, NOW);
		userRepository.saveAndFlush(first);
		UserEntity second = userRepository.saveAndFlush(newUser("other@example.com"));

		assertThatThrownBy(() -> entityManager.createNativeQuery("""
				UPDATE users SET password_reset_token_hash = :hash, password_reset_expires_at = now()
				WHERE id = :id""")
				.setParameter("hash", HASH)
				.setParameter("id", second.getId())
				.executeUpdate())
				.rootCause().hasMessageContaining("uq_users_password_reset_token_hash");
	}

	@Test
	void shouldRejectTokenHashWithoutExpiry() {
		UserEntity saved = userRepository.saveAndFlush(newUser(EMAIL));

		assertThatThrownBy(() -> entityManager.createNativeQuery(
				"UPDATE users SET password_reset_token_hash = :hash WHERE id = :id")
				.setParameter("hash", HASH)
				.setParameter("id", saved.getId())
				.executeUpdate())
				.rootCause().hasMessageContaining("chk_users_password_reset_pair");
	}

	private static UserEntity newUser(String email) {
		return new UserEntity(email, "hash", "Jan", "Kowalski", SupportedCurrency.PLN, NOW);
	}

}
