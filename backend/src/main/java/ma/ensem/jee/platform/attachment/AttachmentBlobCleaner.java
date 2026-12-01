package ma.ensem.jee.platform.attachment;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ma.ensem.jee.platform.common.AfterCommitExecutor;

/**
 * Supprime les blobs de stockage <strong>après</strong> le commit de la transaction qui a retiré leurs
 * lignes : jamais d'E/S S3/disque sous transaction, jamais de blob supprimé si le commit échoue.
 */
@Component
public class AttachmentBlobCleaner {

	private static final Logger log = LoggerFactory.getLogger(AttachmentBlobCleaner.class);

	private final ProjectAttachmentRepository attachmentRepository;
	private final AttachmentStorage storage;
	private final AfterCommitExecutor afterCommitExecutor;

	public AttachmentBlobCleaner(
			ProjectAttachmentRepository attachmentRepository,
			AttachmentStorage storage,
			AfterCommitExecutor afterCommitExecutor) {
		this.attachmentRepository = attachmentRepository;
		this.storage = storage;
		this.afterCommitExecutor = afterCommitExecutor;
	}

	/** À appeler <em>avant</em> la suppression du projet (les lignes partent en cascade). */
	public void deleteProjectBlobsAfterCommit(UUID projectId) {
		List<String> keys = attachmentRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
				.map(ProjectAttachment::getStorageKey)
				.toList();
		deleteAfterCommit(keys);
	}

	public void deleteAfterCommit(Collection<String> storageKeys) {
		if (storageKeys.isEmpty()) {
			return;
		}
		List<String> keys = List.copyOf(storageKeys);
		afterCommitExecutor.run("attachment-blob-cleanup", () -> {
			for (String key : keys) {
				deleteQuietly(key);
			}
		});
	}

	/** Nettoyage immédiat d'un blob orphelin (échec d'insertion après stockage). */
	public void deleteQuietly(String key) {
		try {
			storage.delete(key);
		}
		catch (IOException | RuntimeException ex) {
			log.warn("Impossible de supprimer le blob {} : {}", key, ex.toString());
		}
	}
}
