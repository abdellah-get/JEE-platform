package ma.ensem.jee.platform.task;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;

import ma.ensem.jee.platform.project.ProjectMember;

/**
 * Critères optionnels des listes de tâches. Remplace les requêtes JPQL du type
 * {@code (:param is null or ...)} qui échouent sous PostgreSQL (42P18 : type de paramètre
 * indéterminé) : ici, seuls les prédicats réellement demandés sont générés.
 */
public final class TaskSpecifications {

	private TaskSpecifications() {
	}

	public static Specification<Task> allOf(List<Specification<Task>> specs) {
		Specification<Task> result = null;
		for (Specification<Task> spec : specs) {
			if (spec != null) {
				result = result == null ? spec : result.and(spec);
			}
		}
		return result != null ? result : (root, query, cb) -> cb.conjunction();
	}

	public static Specification<Task> notDone() {
		return (root, query, cb) -> cb.notEqual(root.get("status"), TaskStatus.DONE);
	}

	public static Specification<Task> assigneeSet() {
		return (root, query, cb) -> cb.isNotNull(root.get("assigneeId"));
	}

	public static Specification<Task> assignedTo(UUID userId) {
		return (root, query, cb) -> cb.equal(root.get("assigneeId"), userId);
	}

	public static Specification<Task> optionalStatus(TaskStatus status) {
		return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
	}

	public static Specification<Task> optionalPriority(TaskPriority priority) {
		return priority == null ? null : (root, query, cb) -> cb.equal(root.get("priority"), priority);
	}

	public static Specification<Task> optionalProject(UUID projectId) {
		return projectId == null ? null : (root, query, cb) -> cb.equal(root.get("projectId"), projectId);
	}

	/** Tâches des projets dont l'utilisateur est membre. */
	public static Specification<Task> inProjectsOf(UUID userId) {
		return (root, query, cb) -> {
			var sub = query.subquery(UUID.class);
			var member = sub.from(ProjectMember.class);
			sub.select(member.get("projectId")).where(cb.equal(member.get("userId"), userId));
			return root.get("projectId").in(sub);
		};
	}
}
