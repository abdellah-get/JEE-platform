package ma.ensem.jee.platform.common;

import java.util.Locale;

/**
 * Construit des motifs LIKE sûrs : les jokers {@code %} et {@code _} saisis par l'utilisateur sont
 * échappés avec le caractère {@code !} (déclaré dans la requête via {@code ESCAPE '!'}).
 */
public final class LikePatterns {

	public static final char ESCAPE = '!';

	private LikePatterns() {
	}

	/** Motif « contient », insensible à la casse, sans interprétation des jokers saisis. */
	public static String containsIgnoreCase(String raw) {
		String lower = raw.toLowerCase(Locale.ROOT);
		StringBuilder pattern = new StringBuilder(lower.length() + 2).append('%');
		for (char c : lower.toCharArray()) {
			if (c == ESCAPE || c == '%' || c == '_') {
				pattern.append(ESCAPE);
			}
			pattern.append(c);
		}
		return pattern.append('%').toString();
	}
}
