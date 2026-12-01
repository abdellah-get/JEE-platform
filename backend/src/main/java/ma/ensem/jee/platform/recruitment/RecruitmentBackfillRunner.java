package ma.ensem.jee.platform.recruitment;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Rattrape au démarrage les inscriptions PENDING sans candidature dans le pipeline
 * (comptes antérieurs à V18). Ce travail d'écriture ne doit plus se faire dans
 * {@code GET /api/v1/recruitment/pipeline}. Idempotent et tolérant à un démarrage concurrent
 * (contrainte unique sur user_id).
 */
@Component
@Order(10)
public class RecruitmentBackfillRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(RecruitmentBackfillRunner.class);

	private final RecruitmentEntryRepository entryRepository;

	public RecruitmentBackfillRunner(RecruitmentEntryRepository entryRepository) {
		this.entryRepository = entryRepository;
	}

	@Override
	public void run(ApplicationArguments args) {
		int created = 0;
		for (UUID userId : entryRepository.findPendingUserIdsWithoutEntry()) {
			try {
				entryRepository.save(new RecruitmentEntry(userId, RecruitmentStage.CANDIDATURE));
				created++;
			}
			catch (DataIntegrityViolationException ex) {
				// Créée entre-temps par une autre instance : rien à faire.
			}
		}
		if (created > 0) {
			log.info("Recruitment backfill: {} candidature(s) créée(s) pour des inscriptions PENDING", created);
		}
	}
}
