package ma.ensem.jee.platform.auth.totp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import ma.ensem.jee.platform.auth.JwtProperties;

/**
 * Chiffrement au repos du secret TOTP (AES-256-GCM).
 *
 * <p>Format stocké : {@code v1:<iv base64>:<ciphertext+tag base64>}. Une valeur sans préfixe
 * est considérée comme un secret legacy en clair (lue telle quelle, puis rechiffrée au
 * prochain login 2FA réussi).
 *
 * <p>Clé : {@code app.totp.encryption-key} (32 octets en base64, obligatoire en prod via
 * {@code TOTP_ENCRYPTION_KEY}). En local/test, à défaut, la clé est dérivée du secret JWT.
 */
@Component
public class TotpSecretCipher {

	static final String PREFIX = "v1:";

	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int IV_BYTES = 12;
	private static final int GCM_TAG_BITS = 128;

	private final SecretKeySpec key;
	private final SecureRandom random = new SecureRandom();

	public TotpSecretCipher(
			@Value("${app.totp.encryption-key:}") String configuredKey,
			JwtProperties jwtProperties) {
		this.key = new SecretKeySpec(resolveKey(configuredKey, jwtProperties.getSecret()), "AES");
	}

	static byte[] resolveKey(String configuredKey, String jwtSecret) {
		if (configuredKey != null && !configuredKey.isBlank()) {
			byte[] decoded;
			try {
				decoded = Base64.getDecoder().decode(configuredKey.trim());
			}
			catch (IllegalArgumentException ex) {
				throw new IllegalStateException("TOTP_ENCRYPTION_KEY doit être en base64", ex);
			}
			if (decoded.length != 32) {
				throw new IllegalStateException(
						"TOTP_ENCRYPTION_KEY doit représenter 32 octets (was " + decoded.length + ")");
			}
			return decoded;
		}
		// Repli local/test uniquement : la prod exige une clé dédiée (ProductionSafetyValidator).
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return digest.digest(("jee-totp-encryption-v1|" + (jwtSecret == null ? "" : jwtSecret))
					.getBytes(StandardCharsets.UTF_8));
		}
		catch (Exception ex) {
			throw new IllegalStateException("Dérivation de la clé TOTP impossible", ex);
		}
	}

	public boolean isEncrypted(String stored) {
		return stored != null && stored.startsWith(PREFIX);
	}

	public String encrypt(String plain) {
		try {
			byte[] iv = new byte[IV_BYTES];
			random.nextBytes(iv);
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
			byte[] ciphertext = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			Base64.Encoder enc = Base64.getEncoder();
			return PREFIX + enc.encodeToString(iv) + ":" + enc.encodeToString(ciphertext);
		}
		catch (Exception ex) {
			throw new IllegalStateException("Chiffrement du secret TOTP impossible", ex);
		}
	}

	public String decrypt(String stored) {
		if (!isEncrypted(stored)) {
			return stored;
		}
		try {
			String[] parts = stored.substring(PREFIX.length()).split(":", 2);
			Base64.Decoder dec = Base64.getDecoder();
			byte[] iv = dec.decode(parts[0]);
			byte[] ciphertext = dec.decode(parts[1]);
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
			return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
		}
		catch (Exception ex) {
			throw new IllegalStateException("Déchiffrement du secret TOTP impossible (clé modifiée ?)", ex);
		}
	}
}
