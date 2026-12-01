package ma.ensem.jee.platform.notification;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import ma.ensem.jee.platform.mail.MailService;
import ma.ensem.jee.platform.user.DigestFrequency;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

/**
 * Envoi des digests : une transaction courte <em>par utilisateur</em>, le SMTP hors transaction.
 *
 * <p>Pour chaque utilisateur, le créneau d'envoi est d'abord « réservé » par une mise à jour atomique
 * de {@code lastDigestSentAt} (jamais deux envois, même avec plusieurs instances). Si le mail échoue, la
 * réservation est annulée et seul cet utilisateur est ignoré : le reste du lot continue.
 */
@Service
public class DigestService {

	private static final Logger log = LoggerFactory.getLogger(DigestService.class);

	private final UserRepository userRepository;
	private final NotificationRepository notificationRepository;
	private final MailService mailService;
	private final TransactionTemplate tx;
	private final String appBaseUrl;
	/** Verrou d'exécution local : un seul passage de digest à la fois dans cette instance. */
	private final AtomicBoolean running = new AtomicBoolean(false);

	public DigestService(
			UserRepository userRepository,
			NotificationRepository notificationRepository,
			MailService mailService,
			PlatformTransactionManager transactionManager,
			@Value("${app.password-reset.frontend-base-url:http://localhost:3000}") String appBaseUrl) {
		this.userRepository = userRepository;
		this.notificationRepository = notificationRepository;
		this.mailService = mailService;
		this.tx = new TransactionTemplate(transactionManager);
		this.appBaseUrl = appBaseUrl.endsWith("/")
				? appBaseUrl.substring(0, appBaseUrl.length() - 1)
				: appBaseUrl;
	}

	/** Daily 07:00 UTC — weekly recipients only on Monday. */
	@Scheduled(cron = "${app.digest.cron:0 0 7 * * *}")
	public void sendScheduledDigests() {
		runDigest(false);
	}

	/** Manual / test entry point. Renvoie 0 si un autre passage est déjà en cours. */
	public int runDigest(boolean force) {
		if (!running.compareAndSet(false, true)) {
			log.warn("Digest déjà en cours d'exécution : passage ignoré");
			return 0;
		}
		try {
			List<User> users = userRepository.findByActiveTrueAndEmailDigestEnabledTrue();
			LocalDate today = LocalDate.now(ZoneOffset.UTC);
			int sent = 0;
			int failed = 0;
			for (User user : users) {
				if (!force && !shouldSendToday(user, today)) {
					continue;
				}
				try {
					if (sendDigestForUser(user)) {
						sent++;
					}
				}
				catch (RuntimeException ex) {
					failed++;
					log.warn("Digest en échec pour l'utilisateur {} : {}", user.getId(), ex.toString());
				}
			}
			log.info("Notification digests sent: {} / {} (échecs: {})", sent, users.size(), failed);
			return sent;
		}
		finally {
			running.set(false);
		}
	}

	private boolean shouldSendToday(User user, LocalDate today) {
		if (user.getDigestFrequency() == DigestFrequency.WEEKLY && today.getDayOfWeek() != DayOfWeek.MONDAY) {
			return false;
		}
		Instant last = user.getLastDigestSentAt();
		if (last == null) {
			return true;
		}
		long days = ChronoUnit.DAYS.between(last, Instant.now());
		if (user.getDigestFrequency() == DigestFrequency.DAILY) {
			return days >= 1;
		}
		return days >= 6;
	}

	private boolean sendDigestForUser(User user) {
		Instant previous = user.getLastDigestSentAt();
		Instant claimedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

		// 1) Réservation atomique (transaction courte) : un seul passage concurrent obtient 1.
		boolean claimed = Boolean.TRUE.equals(tx.execute(status -> (previous == null
				? userRepository.claimFirstDigest(user.getId(), claimedAt)
				: userRepository.claimDigestAfter(user.getId(), previous, claimedAt)) == 1));
		if (!claimed) {
			return false;
		}

		Instant since = previous != null ? previous : Instant.now().minus(7, ChronoUnit.DAYS);
		List<Notification> items = notificationRepository
				.findByUserIdAndCreatedAtAfterOrderByCreatedAtDesc(user.getId(), since);
		if (items.isEmpty()) {
			// Rien à envoyer : la réservation reste (équivaut à « digest vide traité »).
			return false;
		}

		String freq = user.getDigestFrequency() == DigestFrequency.DAILY ? "quotidien" : "hebdomadaire";
		String subject = "JEE Platform — Digest " + freq + " (" + items.size() + ")";
		StringBuilder body = new StringBuilder();
		body.append("Bonjour ").append(user.getFirstName()).append(",\n\n");
		body.append("Voici ton digest des notifications récentes :\n\n");
		for (Notification n : items.stream().limit(30).toList()) {
			body.append("• ").append(n.getTitle());
			if (n.getBody() != null && !n.getBody().isBlank()) {
				body.append(" — ").append(n.getBody());
			}
			if (n.getLink() != null && !n.getLink().isBlank()) {
				body.append("\n  ").append(appBaseUrl).append(n.getLink());
			}
			body.append("\n\n");
		}
		body.append("Gère tes préférences : ").append(appBaseUrl).append("/profile\n");

		// 2) SMTP hors transaction ; en cas d'échec on libère la réservation pour un prochain essai.
		try {
			mailService.sendNotificationDigest(user.getEmail(), subject, body.toString());
		}
		catch (RuntimeException ex) {
			tx.executeWithoutResult(status ->
					userRepository.releaseDigestClaim(user.getId(), claimedAt, previous));
			throw ex;
		}
		return true;
	}
}
