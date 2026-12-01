package ma.ensem.jee.platform.common;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Exécute des effets de bord lents (SMTP, S3, suppression de blobs) <strong>après</strong> le commit de
 * la transaction courante, sur un pool borné, afin de ne jamais tenir une connexion JDBC pendant une E/S
 * réseau. Sans transaction active, la tâche est simplement soumise au pool.
 *
 * <p>Les échecs sont journalisés mais n'annulent jamais la transaction métier (déjà validée).
 * {@code app.async.inline=true} exécute la tâche sur le thread appelant (tests déterministes).
 */
@Component
public class AfterCommitExecutor implements DisposableBean {

	private static final Logger log = LoggerFactory.getLogger(AfterCommitExecutor.class);

	private final boolean inline;
	private final ThreadPoolExecutor executor;

	public AfterCommitExecutor(@Value("${app.async.inline:false}") boolean inline) {
		this.inline = inline;
		AtomicInteger counter = new AtomicInteger();
		ThreadFactory factory = runnable -> {
			Thread thread = new Thread(runnable, "after-commit-" + counter.incrementAndGet());
			thread.setDaemon(true);
			return thread;
		};
		this.executor = new ThreadPoolExecutor(
				2, 4, 60, TimeUnit.SECONDS, new LinkedBlockingQueue<>(500), factory);
	}

	public void run(String label, Runnable task) {
		Runnable guarded = () -> {
			try {
				task.run();
			}
			catch (RuntimeException ex) {
				log.warn("Tâche post-commit '{}' en échec : {}", label, ex.toString());
			}
		};
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					submit(label, guarded);
				}
			});
		}
		else {
			submit(label, guarded);
		}
	}

	private void submit(String label, Runnable guarded) {
		if (inline) {
			guarded.run();
			return;
		}
		try {
			executor.execute(guarded);
		}
		catch (RejectedExecutionException ex) {
			log.warn("Tâche post-commit '{}' rejetée (file saturée)", label);
		}
	}

	@Override
	public void destroy() {
		executor.shutdown();
		try {
			executor.awaitTermination(5, TimeUnit.SECONDS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}
}
