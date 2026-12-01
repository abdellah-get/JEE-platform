package ma.ensem.jee.platform.notification;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

	List<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId);

	Page<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

	List<Notification> findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(UUID userId);

	Page<Notification> findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(UUID userId, Pageable pageable);

	long countByUserIdAndReadAtIsNull(UUID userId);

	List<Notification> findByUserIdAndCreatedAtAfterOrderByCreatedAtDesc(UUID userId, Instant createdAt);

	Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

	@Modifying(clearAutomatically = true)
	@Query("""
			update Notification n
			set n.readAt = :now
			where n.userId = :userId and n.readAt is null
			""")
	int markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);

	/** Non lus par utilisateur, en une requête (fan-out d'épinglage sans N+1). */
	@Query("""
			select n.userId as userId, count(n) as total
			from Notification n
			where n.userId in :userIds and n.readAt is null
			group by n.userId
			""")
	List<UnreadTotal> countUnreadByUserIds(@Param("userIds") Collection<UUID> userIds);

	interface UnreadTotal {

		UUID getUserId();

		Long getTotal();
	}
}
