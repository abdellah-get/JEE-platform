package ma.ensem.jee.platform.project;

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

public interface ProjectRepository extends JpaRepository<Project, UUID> {

	/** Verrou pessimiste : sérialise les écritures concurrentes sur un même projet (équipe, budget). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Project p where p.id = :id")
	Optional<Project> findByIdForUpdate(@Param("id") UUID id);

	@Query("""
			select p from Project p
			where p.id in (
			  select m.projectId from ProjectMember m where m.userId = :userId
			)
			order by p.updatedAt desc
			""")
	List<Project> findAllVisibleToMember(@Param("userId") UUID userId);

	@Query("""
			select p from Project p
			where p.id in (
			  select m.projectId from ProjectMember m where m.userId = :userId
			)
			order by p.updatedAt desc
			""")
	Page<Project> findAllVisibleToMember(@Param("userId") UUID userId, Pageable pageable);

	List<Project> findAllByOrderByUpdatedAtDesc();

	Page<Project> findAllByOrderByUpdatedAtDesc(Pageable pageable);

	long countByStatus(ProjectStatus status);

	@Query("select coalesce(avg(p.progressPercent), 0) from Project p")
	double averageProgressPercent();
}
