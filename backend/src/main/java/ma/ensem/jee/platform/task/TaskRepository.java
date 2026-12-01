package ma.ensem.jee.platform.task;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Les listes avec filtres optionnels passent par {@link JpaSpecificationExecutor} (voir
 * {@link TaskSpecifications}) : pas de paramètre nul non typé, compatible PostgreSQL.
 */
public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {

	/** Tâches non terminées assignées (filtre DONE en SQL, avant la pagination / LIMIT). */
	@Query("""
			select t from Task t
			where t.assigneeId = :userId
			  and t.status <> ma.ensem.jee.platform.task.TaskStatus.DONE
			order by t.dueDate asc nulls last, t.updatedAt desc
			""")
	Page<Task> findOpenAssignedPage(@Param("userId") UUID userId, Pageable pageable);

	@Query("""
			select t from Task t
			where t.assigneeId = :userId
			  and t.status <> ma.ensem.jee.platform.task.TaskStatus.DONE
			  and t.projectId in (
			    select m.projectId from ProjectMember m where m.userId = :userId
			  )
			order by t.dueDate asc nulls last, t.updatedAt desc
			""")
	Page<Task> findOpenAssignedToVisibleProjects(@Param("userId") UUID userId, Pageable pageable);

	@Query("""
			select t from Task t
			where t.projectId = :projectId
			order by
				case t.status
					when ma.ensem.jee.platform.task.TaskStatus.TODO then 0
					when ma.ensem.jee.platform.task.TaskStatus.IN_PROGRESS then 1
					when ma.ensem.jee.platform.task.TaskStatus.DONE then 2
				end,
				t.sortOrder asc,
				t.createdAt asc
			""")
	List<Task> findByProjectIdOrdered(@Param("projectId") UUID projectId);

	long countByProjectId(UUID projectId);

	long countByProjectIdAndStatus(UUID projectId, TaskStatus status);

	long countByStatusNot(TaskStatus status);

	@Query("""
			select count(t) from Task t
			where t.status <> ma.ensem.jee.platform.task.TaskStatus.DONE
			  and t.dueDate is not null
			  and t.dueDate < :today
			""")
	long countOverdue(@Param("today") LocalDate today);

	@Query("""
			select count(t) from Task t
			where t.projectId = :projectId
			  and t.status <> ma.ensem.jee.platform.task.TaskStatus.DONE
			""")
	long countOpenByProjectId(@Param("projectId") UUID projectId);

	@Query("""
			select count(t) from Task t
			where t.projectId = :projectId
			  and t.status <> ma.ensem.jee.platform.task.TaskStatus.DONE
			  and t.dueDate is not null
			  and t.dueDate < :today
			""")
	long countOverdueByProjectId(@Param("projectId") UUID projectId, @Param("today") LocalDate today);

	@Query("""
			select t from Task t
			where t.dueDate is not null
			  and t.dueDate >= :from
			  and t.dueDate <= :to
			  and t.status <> ma.ensem.jee.platform.task.TaskStatus.DONE
			order by t.dueDate asc
			""")
	List<Task> findDueBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

	/** {@code pattern} : motif déjà échappé via {@link ma.ensem.jee.platform.common.LikePatterns}. */
	@Query("""
			select t from Task t
			where lower(t.title) like :pattern escape '!'
			   or (t.description is not null and lower(t.description) like :pattern escape '!')
			order by t.updatedAt desc
			""")
	Page<Task> searchByText(@Param("pattern") String pattern, Pageable pageable);
}
