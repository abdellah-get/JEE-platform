package ma.ensem.jee.platform.auth.totp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import org.junit.jupiter.api.Test;

import ma.ensem.jee.platform.auth.JwtProperties;

class TotpSecretCipherTest {

	private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

	private static TotpSecretCipher cipher(String key) {
		JwtProperties jwt = new JwtProperties();
		jwt.setSecret("jee-ensem-test-secret-change-me-32chars-min");
		return new TotpSecretCipher(key, jwt);
	}

	@Test
	void encryptsAndDecryptsRoundTrip() {
		TotpSecretCipher cipher = cipher(KEY);
		String secret = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";

		String stored = cipher.encrypt(secret);

		assertThat(stored).startsWith("v1:").doesNotContain(secret);
		assertThat(cipher.isEncrypted(stored)).isTrue();
		assertThat(cipher.decrypt(stored)).isEqualTo(secret);
	}

	@Test
	void usesFreshIvForEachEncryption() {
		TotpSecretCipher cipher = cipher(KEY);
		assertThat(cipher.encrypt("SAMESECRET")).isNotEqualTo(cipher.encrypt("SAMESECRET"));
	}

	@Test
	void legacyPlaintextIsReturnedUnchanged() {
		TotpSecretCipher cipher = cipher(KEY);

		assertThat(cipher.isEncrypted("JBSWY3DPEHPK3PXP")).isFalse();
		assertThat(cipher.decrypt("JBSWY3DPEHPK3PXP")).isEqualTo("JBSWY3DPEHPK3PXP");
	}

	@Test
	void tamperedCiphertextIsRejected() {
		TotpSecretCipher cipher = cipher(KEY);
		String stored = cipher.encrypt("JBSWY3DPEHPK3PXP");
		char last = stored.charAt(stored.length() - 1);
		String tampered = stored.substring(0, stored.length() - 1) + (last == 'A' ? 'B' : 'A');

		assertThatThrownBy(() -> cipher.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void configuredKeyMustBe32Bytes() {
		String shortKey = Base64.getEncoder().encodeToString(new byte[16]);

		assertThatThrownBy(() -> cipher(shortKey))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32 octets");
	}
}
