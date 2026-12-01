package ma.ensem.jee.platform.event;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRsvpRepository extends JpaRepository<EventRsvp, UUID> {

	Optional<EventRsvp> findByEventIdAndUserId(UUID eventId, UUID userId);

	List<EventRsvp> findByEventIdOrderByUpdatedAtDesc(UUID eventId);

	List<EventRsvp> findByEventIdInAndUserId(Collection<UUID> eventIds, UUID userId);

	long countByEventIdAndStatus(UUID eventId, EventRsvpStatus status);

	/** Comptages par événement et statut, en une seule requête (évite un N+1 sur les listes). */
	@Query("""
			select r.eventId as eventId, r.status as status, count(r) as total
			from EventRsvp r
			where r.eventId in :eventIds
			group by r.eventId, r.status
			""")
	List<RsvpCount> countByEventIdsGrouped(@Param("eventIds") Collection<UUID> eventIds);

	interface RsvpCount {

		UUID getEventId();

		EventRsvpStatus getStatus();

		Long getTotal();
	}

	void deleteByEventIdAndUserId(UUID eventId, UUID userId);
}
