package ma.ensem.jee.platform.user;

import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import ma.ensem.jee.platform.auth.UserPrincipal;

/**
 * Garde-fous autour des comptes ADMIN_TECH : un BUREAU ne peut ni les désactiver, ni les rejeter,
 * ni les faire évoluer dans le pipeline ; et il doit toujours rester au moins un admin technique actif.
 */
@Component
public class AdminTechGuard {

	private final UserRepository userRepository;

	public AdminTechGuard(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	public static void requireCanManage(User target, UserPrincipal actor) {
		if (target.getClubRole() == ClubRole.ADMIN_TECH && actor.getClubRole() != ClubRole.ADMIN_TECH) {
			throw new AccessDeniedException("Seul l'admin technique peut modifier un compte admin technique");
		}
	}

	/**
	 * Refuse de désactiver le dernier admin technique actif. Les lignes ADMIN_TECH actives sont
	 * verrouillées (SELECT ... FOR UPDATE) pour que deux désactivations concurrentes ne passent pas
	 * ensemble.
	 */
	public void requireNotLastActiveAdmin(User target) {
		if (target.getClubRole() != ClubRole.ADMIN_TECH || !target.isActive()) {
			return;
		}
		List<User> activeAdmins = userRepository.findActiveByClubRoleForUpdate(ClubRole.ADMIN_TECH);
		if (activeAdmins.size() <= 1) {
			throw new IllegalArgumentException("Impossible de désactiver le dernier admin technique actif");
		}
	}
}
