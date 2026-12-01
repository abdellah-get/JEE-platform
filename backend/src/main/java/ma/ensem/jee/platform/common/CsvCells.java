package ma.ensem.jee.platform.common;

/**
 * Échappement CSV des cellules texte. Deux protections :
 * <ul>
 *   <li>RFC 4180 : guillemets doublés, valeur entre guillemets si besoin ;</li>
 *   <li>injection de formules : une valeur commençant par {@code = + - @ TAB CR} est préfixée par une
 *       apostrophe pour qu'Excel / LibreOffice la traite comme du texte et non comme une formule.</li>
 * </ul>
 * Les montants numériques ne passent pas par ici (ils sont écrits tels quels).
 */
public final class CsvCells {

	private CsvCells() {
	}

	public static String escape(String value) {
		if (value == null) {
			return "";
		}
		String safe = isFormulaTrigger(value) ? "'" + value : value;
		String escaped = safe.replace("\"", "\"\"");
		if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r")) {
			return "\"" + escaped + "\"";
		}
		return escaped;
	}

	private static boolean isFormulaTrigger(String value) {
		if (value.isEmpty()) {
			return false;
		}
		char first = value.charAt(0);
		return first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r';
	}
}
