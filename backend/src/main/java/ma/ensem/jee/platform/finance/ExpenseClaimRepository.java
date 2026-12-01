package ma.ensem.jee.platform.finance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseClaimRepository extends JpaRepository<ExpenseClaim, UUID> {

	/**
	 * Transition atomique PENDING -> décision : une seule requête concurrente peut passer
	 * (retourne 1), les autres obtiennent 0.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update ExpenseClaim c
			set c.status = :status, c.decidedBy = :decidedBy, c.decidedAt = :now,
			    c.decisionNote = :note, c.updatedAt = :now
			where c.id = :id
			  and c.status = ma.ensem.jee.platform.finance.ExpenseClaimStatus.PENDING
			""")
	int decideIfPending(
			@Param("id") UUID id,
			@Param("status") ExpenseClaimStatus status,
			@Param("decidedBy") UUID decidedBy,
			@Param("now") Instant now,
			@Param("note") String note);

	List<ExpenseClaim> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

	Page<ExpenseClaim> findByStatusOrderByCreatedAtDesc(ExpenseClaimStatus status, Pageable pageable);

	Page<ExpenseClaim> findAllByOrderByCreatedAtDesc(Pageable pageable);

	@Query("""
			select coalesce(sum(e.amountCents), 0) from ExpenseClaim e
			where e.projectId = :projectId
			  and e.status = ma.ensem.jee.platform.finance.ExpenseClaimStatus.APPROVED
			""")
	long sumApprovedByProjectId(@Param("projectId") UUID projectId);

	/** Total des dépenses approuvées par projet, en une seule requête (budget ou non). */
	@Query("""
			select e.projectId as projectId, sum(e.amountCents) as totalCents
			from ExpenseClaim e
			where e.status = ma.ensem.jee.platform.finance.ExpenseClaimStatus.APPROVED
			group by e.projectId
			""")
	List<ApprovedTotal> sumApprovedGroupedByProject();

	interface ApprovedTotal {

		UUID getProjectId();

		Long getTotalCents();
	}
}
