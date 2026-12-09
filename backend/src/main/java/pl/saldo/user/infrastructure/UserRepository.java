package pl.saldo.user.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import pl.saldo.user.domain.UserEntity;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

	boolean existsByEmailIgnoreCase(String email);

	Optional<UserEntity> findByEmailIgnoreCase(String email);

	// Row lock held until the transaction ends. Every use case that modifies a user must load it through this method:
	// Hibernate writes all columns, so an unlocked update could restore a stale password hash. Reads (including the
	// JWT filter) keep using findById. The text between "find" and "By" is only a label.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<UserEntity> findForUpdateById(UUID id);

	// Same contract as findForUpdateById: the query that loads the row also locks it, so the state is current. A plain
	// lookup first would leave a stale copy in the persistence context. Used when a reset is requested.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<UserEntity> findForUpdateByEmailIgnoreCase(String email);

	// Locks the row of the token owner. When a concurrent confirmation commits first, the waiting query no longer
	// matches the cleared hash and returns nothing, so a token cannot be used twice.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<UserEntity> findForUpdateByPasswordResetTokenHash(String tokenHash);

	// Recipients of the weekly digest. The id order only makes every run deterministic.
	List<UserEntity> findByWeeklyEmailDigestEnabledTrueOrderByIdAsc();

}
