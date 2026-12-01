package ma.ensem.jee.platform.event;

import java.time.Instant;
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

public interface ClubEventRepository extends JpaRepository<ClubEvent, UUID> {

	/** Verrou pessimiste : sérialise les RSVP concurrents d'un même événement (unicité event/user). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from ClubEvent e where e.id = :id")
	Optional<ClubEvent> findByIdForUpdate(@Param("id") UUID id);

	List<ClubEvent> findAllByOrderByPinnedDescStartsAtAsc();

	Page<ClubEvent> findAllByOrderByPinnedDescStartsAtAsc(Pageable pageable);

	@Query("""
			select e from ClubEvent e
			where e.startsAt < :to
			  and (e.endsAt is null or e.endsAt >= :from)
			order by e.startsAt asc
			""")
	List<ClubEvent> findOverlapping(@Param("from") Instant from, @Param("to") Instant to);
}
