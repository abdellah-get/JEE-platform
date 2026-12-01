package ma.ensem.jee.platform.user;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

	Optional<User> findByEmailIgnoreCase(String email);

	/** Verrou pessimiste : sérialise les opérations 2FA concurrentes d'un même utilisateur. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :id")
	Optional<User> findByIdForUpdate(@Param("id") UUID id);

	boolean existsByEmailIgnoreCase(String email);

	List<User> findByActiveTrueOrderByLastNameAscFirstNameAsc();

	List<User> findByActiveTrueAndEmailDigestEnabledTrue();

	List<User> findAllByOrderByLastNameAscFirstNameAsc();

	Page<User> findAllByOrderByLastNameAscFirstNameAsc(Pageable pageable);

	Page<User> findByMembershipStatusOrderByLastNameAscFirstNameAsc(MembershipStatus membershipStatus, Pageable pageable);

	long countByClubRoleAndActiveTrue(ClubRole clubRole);

	/** Verrou sur les comptes actifs d'un rôle : sérialise les désactivations concurrentes (dernier admin). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.clubRole = :clubRole and u.active = true")
	List<User> findActiveByClubRoleForUpdate(@Param("clubRole") ClubRole clubRole);
}
