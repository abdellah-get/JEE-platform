package ma.ensem.jee.platform.common;

import java.util.Locale;

/**
 * Un email est une identité : la casse ne crée pas un autre compte.
 */
public final class Emails {

	private Emails() {
	}

	public static String normalize(String email) {
		if (email == null) {
			return null;
		}
		return email.trim().toLowerCase(Locale.ROOT);
	}
}
