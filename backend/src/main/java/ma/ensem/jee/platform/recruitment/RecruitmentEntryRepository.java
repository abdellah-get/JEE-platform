package ma.ensem.jee.platform.recruitment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RecruitmentEntryRepository extends JpaRepository<RecruitmentEntry, UUID> {

	/** Utilisateurs en attente d'adhésion qui n'ont pas encore de candidature dans le pipeline. */
	@Query("""
			select u.id from User u
			where u.membershipStatus = ma.ensem.jee.platform.user.MembershipStatus.PENDING
			  and not exists (select 1 from RecruitmentEntry e where e.userId = u.id)
			""")
	List<UUID> findPendingUserIdsWithoutEntry();

	Optional<RecruitmentEntry> findByUserId(UUID userId);

	List<RecruitmentEntry> findAllByOrderByUpdatedAtDesc();

	List<RecruitmentEntry> findByStageOrderByUpdatedAtDesc(RecruitmentStage stage);

	boolean existsByUserId(UUID userId);
}
