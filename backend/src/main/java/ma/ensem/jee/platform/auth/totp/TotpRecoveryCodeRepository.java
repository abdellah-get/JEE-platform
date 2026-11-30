package ma.ensem.jee.platform.auth.totp;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TotpRecoveryCodeRepository extends JpaRepository<TotpRecoveryCode, UUID> {

	List<TotpRecoveryCode> findByUserIdAndUsedAtIsNull(UUID userId);

	/**
	 * Consommation atomique : une seule requête peut passer {@code used_at} de NULL à une date.
	 * Retourne 1 si ce code a été consommé par l'appelant, 0 s'il était déjà utilisé ou inconnu.
	 */
	@Modifying
	@Query("update TotpRecoveryCode c set c.usedAt = :now "
			+ "where c.userId = :userId and c.codeHash = :codeHash and c.usedAt is null")
	int consumeIfUnused(@Param("userId") UUID userId, @Param("codeHash") String codeHash, @Param("now") Instant now);

	void deleteByUserId(UUID userId);

	long countByUserIdAndUsedAtIsNull(UUID userId);
}
