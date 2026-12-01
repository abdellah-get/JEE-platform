package ma.ensem.jee.platform.user;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensem.jee.platform.audit.AuditService;
import ma.ensem.jee.platform.auth.SecurityUtils;
import ma.ensem.jee.platform.auth.SessionRevocationService;
import ma.ensem.jee.platform.auth.UserPrincipal;
import ma.ensem.jee.platform.common.PageResponse;
import ma.ensem.jee.platform.common.ResourceNotFoundException;
import ma.ensem.jee.platform.recruitment.RecruitmentEntry;
import ma.ensem.jee.platform.recruitment.RecruitmentEntryRepository;
import ma.ensem.jee.platform.recruitment.RecruitmentStage;
import ma.ensem.jee.platform.user.dto.AdminUserResponse;
import ma.ensem.jee.platform.user.dto.DecideMembershipRequest;
import ma.ensem.jee.platform.user.dto.MembershipDecision;
import ma.ensem.jee.platform.user.dto.UpdateClubRoleRequest;
import ma.ensem.jee.platform.user.dto.UpdateUserActiveRequest;

@Service
public class AdminUserService {

	private final UserRepository userRepository;
	private final AuditService auditService;
	private final RecruitmentEntryRepository recruitmentEntryRepository;
	private final AdminTechGuard adminTechGuard;
	private final SessionRevocationService sessionRevocationService;

	public AdminUserService(
			UserRepository userRepository,
			AuditService auditService,
			RecruitmentEntryRepository recruitmentEntryRepository,
			AdminTechGuard adminTechGuard,
			SessionRevocationService sessionRevocationService) {
		this.userRepository = userRepository;
		this.auditService = auditService;
		this.recruitmentEntryRepository = recruitmentEntryRepository;
		this.adminTechGuard = adminTechGuard;
		this.sessionRevocationService = sessionRevocationService;
	}

	@Transactional(readOnly = true)
	public PageResponse<AdminUserResponse> listAll(MembershipStatus membership, int page, int size) {
		requireBureauOrAdmin();
		var pageable = PageResponse.toPageable(page, size);
		Page<User> users = membership == null
				? userRepository.findAllByOrderByLastNameAscFirstNameAsc(pageable)
				: userRepository.findByMembershipStatusOrderByLastNameAscFirstNameAsc(membership, pageable);
		return PageResponse.from(users.map(AdminUserResponse::from));
	}

	@Transactional
	public AdminUserResponse updateActive(UUID userId, UpdateUserActiveRequest request) {
		UserPrincipal current = requireBureauOrAdmin();
		User target = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

		if (target.getId().equals(current.getId()) && Boolean.FALSE.equals(request.active())) {
			throw new IllegalArgumentException("Tu ne peux pas désactiver ton propre compte");
		}
		AdminTechGuard.requireCanManage(target, current);

		boolean active = Boolean.TRUE.equals(request.active());
		if (!active) {
			adminTechGuard.requireNotLastActiveAdmin(target);
		}
		boolean previous = target.isActive();
		target.setActive(active);
		if (active) {
			target.setMembershipStatus(MembershipStatus.APPROVED);
		}
		else {
			if (target.getMembershipStatus() == MembershipStatus.PENDING) {
				target.setMembershipStatus(MembershipStatus.REJECTED);
			}
			sessionRevocationService.revokeAllSessions(target.getId());
		}
		auditService.record(
				current,
				active ? "USER_ACTIVATE" : "USER_DEACTIVATE",
				"USER",
				target.getId(),
				(active ? "Activation" : "Désactivation") + " de " + target.getEmail(),
				"{\"fromActive\":" + previous + ",\"toActive\":" + active + "}");
		return AdminUserResponse.from(target);
	}

	@Transactional
	public AdminUserResponse decideMembership(UUID userId, DecideMembershipRequest request) {
		UserPrincipal current = requireBureauOrAdmin();
		User target = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

		if (target.getId().equals(current.getId())) {
			throw new IllegalArgumentException("Tu ne peux pas décider de ton propre compte");
		}
		AdminTechGuard.requireCanManage(target, current);

		if (request.decision() == MembershipDecision.APPROVE) {
			target.setMembershipStatus(MembershipStatus.APPROVED);
			target.setActive(true);
			syncRecruitmentStage(target.getId(), RecruitmentStage.ACCEPTED);
		}
		else if (request.decision() == MembershipDecision.REJECT) {
			adminTechGuard.requireNotLastActiveAdmin(target);
			target.setMembershipStatus(MembershipStatus.REJECTED);
			target.setActive(false);
			sessionRevocationService.revokeAllSessions(target.getId());
			syncRecruitmentStage(target.getId(), RecruitmentStage.REJECTED);
		}
		else {
			throw new IllegalArgumentException("Décision invalide");
		}
		auditService.record(
				current,
				request.decision() == MembershipDecision.APPROVE
						? "MEMBERSHIP_APPROVE"
						: "MEMBERSHIP_REJECT",
				"USER",
				target.getId(),
				"Décision adhésion " + request.decision().name() + " pour " + target.getEmail(),
				"{\"decision\":\"" + request.decision().name() + "\"}");
		return AdminUserResponse.from(target);
	}

	@Transactional
	public AdminUserResponse updateRole(UUID userId, UpdateClubRoleRequest request) {
		UserPrincipal current = requireAdminTech();
		User target = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

		ClubRole newRole = request.clubRole();
		if (target.getId().equals(current.getId()) && newRole != ClubRole.ADMIN_TECH) {
			throw new IllegalArgumentException("Tu ne peux pas retirer ton propre rôle ADMIN_TECH");
		}

		if (target.getClubRole() == ClubRole.ADMIN_TECH
				&& newRole != ClubRole.ADMIN_TECH
				&& target.isActive()
				&& userRepository.findActiveByClubRoleForUpdate(ClubRole.ADMIN_TECH).size() <= 1) {
			throw new IllegalArgumentException("Impossible de rétrograder le dernier admin technique actif");
		}

		ClubRole previous = target.getClubRole();
		target.setClubRole(newRole);
		auditService.record(
				current,
				"USER_ROLE_CHANGE",
				"USER",
				target.getId(),
				"Rôle " + previous + " → " + newRole + " pour " + target.getEmail(),
				"{\"from\":\"" + previous + "\",\"to\":\"" + newRole + "\"}");
		return AdminUserResponse.from(target);
	}

	private UserPrincipal requireBureauOrAdmin() {
		UserPrincipal current = SecurityUtils.currentUser();
		if (current.getClubRole() != ClubRole.BUREAU && current.getClubRole() != ClubRole.ADMIN_TECH) {
			throw new AccessDeniedException("Réservé au bureau ou à l'admin technique");
		}
		return current;
	}

	private UserPrincipal requireAdminTech() {
		UserPrincipal current = SecurityUtils.currentUser();
		if (current.getClubRole() != ClubRole.ADMIN_TECH) {
			throw new AccessDeniedException("Seul l'admin technique peut modifier les rôles club");
		}
		return current;
	}

	private void syncRecruitmentStage(UUID userId, RecruitmentStage stage) {
		recruitmentEntryRepository.findByUserId(userId).ifPresentOrElse(entry -> {
			entry.setStage(stage);
			entry.setDecidedAt(java.time.Instant.now());
		}, () -> {
			RecruitmentEntry entry = new RecruitmentEntry(userId, stage);
			entry.setDecidedAt(java.time.Instant.now());
			recruitmentEntryRepository.save(entry);
		});
	}
}
