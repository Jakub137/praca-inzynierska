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

	// Recipients of the weekly digest. The id order only makes every run deterministic.
	List<UserEntity> findByWeeklyEmailDigestEnabledTrueOrderByIdAsc();

}
