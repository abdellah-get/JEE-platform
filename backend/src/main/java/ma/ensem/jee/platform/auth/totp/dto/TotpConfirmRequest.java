package ma.ensem.jee.platform.auth.totp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Code TOTP (6 chiffres) ou code de secours (8 chiffres), éventuellement saisi avec des espaces
 * (ex. "1234 5678"). La normalisation des espaces est faite côté service.
 */
public record TotpConfirmRequest(
		@NotBlank @Size(min = 6, max = 16) String code) {
}
