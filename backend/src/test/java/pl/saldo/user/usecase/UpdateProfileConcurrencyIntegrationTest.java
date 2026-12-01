package pl.saldo.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.user.api.UserResponse;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

// Deliberately not @Transactional: each thread needs its own committed transaction.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UpdateProfileConcurrencyIntegrationTest {

	private static final int TIMEOUT_SECONDS = 10;
	private static final long POLL_INTERVAL_MILLIS = 50;
	private static final String OLD_HASH = "old-hash";
	private static final String NEW_HASH = "new-hash";
	private static final String LOCK_WAITERS_SQL = """
			SELECT count(*) FROM pg_stat_activity
			WHERE datname = current_database() AND wait_event_type = 'Lock'""";

	private final UpdateProfileUseCase updateProfileUseCase;
	private final UserRepository userRepository;
	private final JdbcTemplate jdbcTemplate;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	private UserEntity user;

	@Autowired
	UpdateProfileConcurrencyIntegrationTest(UpdateProfileUseCase updateProfileUseCase, UserRepository userRepository,
			JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager, Clock clock) {
		this.updateProfileUseCase = updateProfileUseCase;
		this.userRepository = userRepository;
		this.jdbcTemplate = jdbcTemplate;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	@BeforeEach
	void setUp() {
		user = userRepository.saveAndFlush(new UserEntity(
				"profil.wspolbieznosc@example.com", OLD_HASH, "Jan", "Kowalski", SupportedCurrency.PLN,
				Instant.now(clock)));
	}

	@AfterEach
	void tearDown() {
		userRepository.deleteById(user.getId());
	}

	@Test
	void shouldNotRestoreOldPasswordHashWhenPasswordChangesDuringProfileUpdate() throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch passwordWritten = new CountDownLatch(1);
		CountDownLatch commitAllowed = new CountDownLatch(1);
		try {
			Future<?> passwordChange = executor.submit(() -> changePasswordAndHold(passwordWritten, commitAllowed));
			await(passwordWritten);
			Future<UserResponse> profileUpdate = executor.submit(() -> updateProfileUseCase.execute(
					user.getId(), new UpdateProfileCommand("Anna", "Nowak", SupportedCurrency.EUR)));
			waitUntilBlocked(profileUpdate);
			commitAllowed.countDown();

			// get() rethrows an exception from the thread, so a failure there cannot disappear silently.
			passwordChange.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
			profileUpdate.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} finally {
			commitAllowed.countDown();
			executor.shutdownNow();
		}

		assertThat(executor.awaitTermination(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
		UserEntity stored = userRepository.findById(user.getId()).orElseThrow();
		assertThat(stored.getPasswordHash()).isEqualTo(NEW_HASH);
		assertThat(stored.getFirstName()).isEqualTo("Anna");
	}

	// Plain SQL stands in for a password change: the UPDATE locks the row until the transaction commits.
	private void changePasswordAndHold(CountDownLatch passwordWritten, CountDownLatch commitAllowed) {
		transactionTemplate.executeWithoutResult(status -> {
			jdbcTemplate.update("UPDATE users SET password_hash = ? WHERE id = ?", NEW_HASH, user.getId());
			passwordWritten.countDown();
			await(commitAllowed);
		});
	}

	// With the lock the update waits at its SELECT, without it at its UPDATE (after reading the old hash). In both
	// cases the first transaction commits only after the second one is already waiting, so the result is repeatable.
	private void waitUntilBlocked(Future<?> blocked) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (Integer.valueOf(0).equals(jdbcTemplate.queryForObject(LOCK_WAITERS_SQL, Integer.class))) {
			if (blocked.isDone()) {
				blocked.get();
				fail("The profile update finished without waiting for the row lock");
			}
			assertThat(System.nanoTime()).as("waiting for a blocked database session").isLessThan(deadline);
			Thread.sleep(POLL_INTERVAL_MILLIS);
		}
	}

	private static void await(CountDownLatch latch) {
		try {
			if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
				throw new IllegalStateException("Timed out waiting for the other thread");
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}

}
