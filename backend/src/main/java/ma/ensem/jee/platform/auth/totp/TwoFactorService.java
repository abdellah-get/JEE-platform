package ma.ensem.jee.platform.auth.totp;

import java.time.Instant;
import java.util.Arrays;
import java.util.OptionalLong;
import java.util.UUID;

import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensem.jee.platform.auth.AuthService;
import ma.ensem.jee.platform.auth.JwtService;
import ma.ensem.jee.platform.auth.SecurityUtils;
import ma.ensem.jee.platform.auth.TokenHashes;
import ma.ensem.jee.platform.auth.UserPrincipal;
import ma.ensem.jee.platform.auth.totp.dto.TotpConfirmRequest;
import ma.ensem.jee.platform.auth.totp.dto.TotpSetupResponse;
import ma.ensem.jee.platform.auth.totp.dto.TotpStatusResponse;
import ma.ensem.jee.platform.auth.totp.dto.VerifyTwoFactorRequest;
import ma.ensem.jee.platform.common.BadRequestException;
import ma.ensem.jee.platform.common.ResourceNotFoundException;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

@Service
public class TwoFactorService {

	private static final String ISSUER = "JEE Platform";

	private final UserRepository userRepository;
	private final TotpService totpService;
	private final TotpSecretCipher secretCipher;
	private final TotpRecoveryCodeRepository recoveryCodeRepository;
	private final JwtService jwtService;
	private final AuthService authService;

	public TwoFactorService(
			UserRepository userRepository,
			TotpService totpService,
			TotpSecretCipher secretCipher,
			TotpRecoveryCodeRepository recoveryCodeRepository,
			JwtService jwtService,
			@Lazy AuthService authService) {
		this.userRepository = userRepository;
		this.totpService = totpService;
		this.secretCipher = secretCipher;
		this.recoveryCodeRepository = recoveryCodeRepository;
		this.jwtService = jwtService;
		this.authService = authService;
	}

	@Transactional(readOnly = true)
	public TotpStatusResponse status() {
		User user = currentUserEntity();
		return new TotpStatusResponse(
				user.isTotpEnabled(),
				user.getTotpSecret() != null && !user.isTotpEnabled(),
				recoveryCodeRepository.countByUserIdAndUsedAtIsNull(user.getId()));
	}

	@Transactional
	public TotpSetupResponse beginSetup() {
		User user = lockedCurrentUser();
		if (user.isTotpEnabled()) {
			throw new BadRequestException("2FA déjà activée. Désactive-la d’abord pour recommencer.");
		}
		String secret = totpService.generateSecret();
		user.setTotpSecret(secretCipher.encrypt(secret));
		user.setTotpEnabled(false);
		user.setTotpConfirmedAt(null);
		user.setOtpLastStep(null);
		recoveryCodeRepository.deleteByUserId(user.getId());
		String[] rawCodes = totpService.generateRecoveryCodes(8);
		for (String code : rawCodes) {
			recoveryCodeRepository.save(new TotpRecoveryCode(user.getId(), TokenHashes.sha256(code)));
		}
		return new TotpSetupResponse(
				secret,
				totpService.otpAuthUri(user.getEmail(), secret, ISSUER),
				Arrays.asList(rawCodes));
	}

	@Transactional
	public TotpStatusResponse confirmSetup(TotpConfirmRequest request) {
		User user = lockedCurrentUser();
		String secret = secretOf(user);
		if (secret == null) {
			throw new BadRequestException("Démarre d’abord la configuration 2FA");
		}
		OptionalLong step = freshTotpStep(user, secret, normalizeCode(request.code()));
		if (step.isEmpty()) {
			throw new BadRequestException("Code TOTP invalide ou déjà utilisé");
		}
		user.setOtpLastStep(step.getAsLong());
		user.setTotpEnabled(true);
		user.setTotpConfirmedAt(Instant.now());
		return status();
	}

	@Transactional
	public TotpStatusResponse disable(TotpConfirmRequest request) {
		User user = lockedCurrentUser();
		if (!user.isTotpEnabled()) {
			throw new BadRequestException("2FA n’est pas activée");
		}
		String code = normalizeCode(request.code());
		OptionalLong step = freshTotpStep(user, secretOf(user), code);
		if (step.isPresent()) {
			user.setOtpLastStep(step.getAsLong());
		}
		else if (!consumeRecoveryCode(user.getId(), code)) {
			throw new BadRequestException("Code invalide");
		}
		user.setTotpSecret(null);
		user.setTotpEnabled(false);
		user.setTotpConfirmedAt(null);
		user.setOtpLastStep(null);
		recoveryCodeRepository.deleteByUserId(user.getId());
		return status();
	}

	@Transactional
	public AuthService.AuthResult verifyLogin(VerifyTwoFactorRequest request) {
		UUID userId;
		try {
			var claims = jwtService.parseClaims(request.preAuthToken());
			if (!jwtService.isPreAuthToken(claims)) {
				throw new BadCredentialsException("Jeton 2FA invalide");
			}
			userId = jwtService.getUserId(claims);
		}
		catch (Exception ex) {
			throw new BadCredentialsException("Jeton 2FA invalide ou expiré");
		}
		// Verrou ligne : deux vérifications concurrentes du même compte passent l'une après l'autre.
		User user = userRepository.findByIdForUpdate(userId)
				.orElseThrow(() -> new BadCredentialsException("Jeton 2FA invalide"));
		if (!user.isActive() || !user.isTotpEnabled()) {
			throw new BadCredentialsException("2FA non disponible");
		}
		String code = normalizeCode(request.code());
		String secret = secretOf(user);
		OptionalLong step = freshTotpStep(user, secret, code);
		if (step.isPresent()) {
			user.setOtpLastStep(step.getAsLong());
		}
		else if (!consumeRecoveryCode(user.getId(), code)) {
			throw new BadCredentialsException("Code 2FA incorrect");
		}
		// Migration douce : un secret legacy en clair est rechiffré au premier login 2FA réussi.
		if (secret != null && !secretCipher.isEncrypted(user.getTotpSecret())) {
			user.setTotpSecret(secretCipher.encrypt(secret));
		}
		return authService.completeLoginAfterTwoFactor(user);
	}

	/**
	 * Pas TOTP correspondant au code, uniquement s'il n'a pas déjà été consommé (anti-rejeu).
	 */
	private OptionalLong freshTotpStep(User user, String secret, String code) {
		OptionalLong step = totpService.matchingStep(secret, code);
		if (step.isEmpty()) {
			return OptionalLong.empty();
		}
		Long lastStep = user.getOtpLastStep();
		if (lastStep != null && step.getAsLong() <= lastStep) {
			return OptionalLong.empty();
		}
		return step;
	}

	private boolean consumeRecoveryCode(UUID userId, String normalizedCode) {
		if (!normalizedCode.matches("\\d{8}")) {
			return false;
		}
		String hash = TokenHashes.sha256(normalizedCode);
		return recoveryCodeRepository.consumeIfUnused(userId, hash, Instant.now()) == 1;
	}

	private String secretOf(User user) {
		return user.getTotpSecret() == null ? null : secretCipher.decrypt(user.getTotpSecret());
	}

	private static String normalizeCode(String code) {
		return code == null ? "" : code.replaceAll("\\s", "");
	}

	private User lockedCurrentUser() {
		UserPrincipal principal = SecurityUtils.currentUser();
		return userRepository.findByIdForUpdate(principal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
	}

	private User currentUserEntity() {
		UserPrincipal principal = SecurityUtils.currentUser();
		return userRepository.findById(principal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
	}
}
