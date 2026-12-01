package ma.ensem.jee.platform.auth;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import ma.ensem.jee.platform.notification.NotificationSseHub;

/**
 * Coupe toutes les sessions d'un utilisateur : refresh tokens révoqués et flux SSE fermés.
 * Les access tokens sont déjà neutralisés côté requête (JwtAuthenticationFilter recharge
 * l'utilisateur et ignore les comptes inactifs).
 */
@Service
public class SessionRevocationService {

	private final RefreshTokenRepository refreshTokenRepository;
	private final NotificationSseHub sseHub;

	public SessionRevocationService(RefreshTokenRepository refreshTokenRepository, NotificationSseHub sseHub) {
		this.refreshTokenRepository = refreshTokenRepository;
		this.sseHub = sseHub;
	}

	public void revokeAllSessions(UUID userId) {
		refreshTokenRepository.revokeAllForUser(userId, Instant.now());
		sseHub.completeAll(userId);
	}
}
