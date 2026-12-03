package ma.ensem.jee.platform.auth;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensem.jee.platform.auth.dto.ForgotPasswordRequest;
import ma.ensem.jee.platform.auth.dto.ResetPasswordRequest;
import ma.ensem.jee.platform.common.AfterCommitExecutor;
import ma.ensem.jee.platform.common.Emails;
import ma.ensem.jee.platform.mail.MailService;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

@Service
public class PasswordResetService {

	private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository userRepository;
	private final PasswordResetTokenRepository tokenRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final MailService mailService;
	private final AfterCommitExecutor afterCommitExecutor;
	private final PasswordResetProperties properties;

	public PasswordResetService(
			UserRepository userRepository,
			PasswordResetTokenRepository tokenRepository,
			RefreshTokenRepository refreshTokenRepository,
			PasswordEncoder passwordEncoder,
			MailService mailService,
			AfterCommitExecutor afterCommitExecutor,
			PasswordResetProperties properties) {
		this.afterCommitExecutor = afterCommitExecutor;
		this.userRepository = userRepository;
		this.tokenRepository = tokenRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.passwordEncoder = passwordEncoder;
		this.mailService = mailService;
		this.properties = properties;
	}

	/**
	 * Always succeeds from the caller's perspective (anti-enumeration).
	 */
	@Transactional
	public void forgotPassword(ForgotPasswordRequest request) {
		String email = Emails.normalize(request.email());
		userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
			if (!user.isActive()) {
				log.info("Password reset skipped for inactive user {}", email);
				return;
			}
			Instant now = Instant.now();
			tokenRepository.invalidateOpenTokensForUser(user.getId(), now);

			String rawToken = generateRawToken();
			Instant expiresAt = now.plusSeconds(properties.getTtlMinutes() * 60);
			tokenRepository.save(new PasswordResetToken(user, TokenHashes.sha256(rawToken), expiresAt));

			String base = properties.getFrontendBaseUrl().replaceAll("/$", "");
			String resetUrl = base + "/reset-password?token=" + rawToken;
			// SMTP après commit et hors transaction : un serveur mail lent ne bloque ni la connexion JDBC
			// ni ne révèle l'existence du compte (timing / 500).
			String recipient = user.getEmail();
			afterCommitExecutor.run("password-reset-mail",
					() -> mailService.sendPasswordReset(recipient, resetUrl));
		});
	}

	@Transactional
	public void resetPassword(ResetPasswordRequest request) {
		String hash = TokenHashes.sha256(request.token().trim());
		PasswordResetToken token = tokenRepository.findByTokenHashAndUsedAtIsNull(hash)
				.orElseThrow(() -> new BadCredentialsException("Lien de réinitialisation invalide ou expiré"));

		Instant now = Instant.now();
		if (token.isExpired(now)) {
			throw new BadCredentialsException("Lien de réinitialisation invalide ou expiré");
		}

		User user = token.getUser();
		if (!user.isActive()) {
			throw new BadCredentialsException("Compte désactivé");
		}

		user.setPasswordHash(passwordEncoder.encode(request.password()));
		userRepository.saveAndFlush(user);
		token.markUsed();
		tokenRepository.invalidateOpenTokensForUser(user.getId(), now);
		refreshTokenRepository.revokeAllForUser(user.getId(), now);
	}

	private static String generateRawToken() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
