package ma.ensem.jee.platform.project;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensem.jee.platform.auth.SecurityUtils;
import ma.ensem.jee.platform.auth.UserPrincipal;
import ma.ensem.jee.platform.attachment.AttachmentBlobCleaner;
import ma.ensem.jee.platform.common.AfterCommitExecutor;
import ma.ensem.jee.platform.common.BadRequestException;
import ma.ensem.jee.platform.common.Emails;
import ma.ensem.jee.platform.common.PageResponse;
import ma.ensem.jee.platform.common.ResourceNotFoundException;
import ma.ensem.jee.platform.mail.MailService;
import ma.ensem.jee.platform.project.dto.CreateProjectRequest;
import ma.ensem.jee.platform.project.dto.InviteMemberRequest;
import ma.ensem.jee.platform.project.dto.InviteMemberResponse;
import ma.ensem.jee.platform.project.dto.ProjectActivityResponse;
import ma.ensem.jee.platform.project.dto.ProjectMemberRequest;
import ma.ensem.jee.platform.project.dto.ProjectMemberResponse;
import ma.ensem.jee.platform.project.dto.ProjectResponse;
import ma.ensem.jee.platform.project.dto.ReplaceMembersRequest;
import ma.ensem.jee.platform.project.dto.UpdateProjectRequest;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

@Service
public class ProjectService {

	private final ProjectRepository projectRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final ProjectAccessService accessService;
	private final ProjectActivityService activityService;
	private final UserRepository userRepository;
	private final MailService mailService;
	private final AfterCommitExecutor afterCommitExecutor;
	private final AttachmentBlobCleaner blobCleaner;
	private final String frontendBaseUrl;

	public ProjectService(
			ProjectRepository projectRepository,
			ProjectMemberRepository projectMemberRepository,
			ProjectAccessService accessService,
			ProjectActivityService activityService,
			UserRepository userRepository,
			MailService mailService,
			AfterCommitExecutor afterCommitExecutor,
			AttachmentBlobCleaner blobCleaner,
			@Value("${app.password-reset.frontend-base-url:http://localhost:3000}") String frontendBaseUrl) {
		this.projectRepository = projectRepository;
		this.projectMemberRepository = projectMemberRepository;
		this.accessService = accessService;
		this.activityService = activityService;
		this.userRepository = userRepository;
		this.mailService = mailService;
		this.afterCommitExecutor = afterCommitExecutor;
		this.blobCleaner = blobCleaner;
		this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
				? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
				: frontendBaseUrl;
	}

	@Transactional
	public ProjectResponse create(CreateProjectRequest request) {
		UserPrincipal current = SecurityUtils.currentUser();
		accessService.requireCanCreate(current);

		ProjectStatus status = request.status() != null ? request.status() : ProjectStatus.BROUILLON;
		Project project = new Project(
				request.name().trim(),
				normalizeDescription(request.description()),
				status,
				current.getId());
		projectRepository.save(project);

		if (request.chefUserId() != null) {
			User chef = userRepository.findById(request.chefUserId())
					.orElseThrow(() -> new ResourceNotFoundException("Chef de projet introuvable"));
			if (!chef.isActive()) {
				throw new IllegalArgumentException("Le chef désigné est inactif");
			}
			projectMemberRepository.save(new ProjectMember(project.getId(), chef.getId(), ProjectRole.CHEF_PROJET));
		}

		ProjectRole myRole = accessService.findRole(project.getId(), current.getId()).orElse(null);
		return ProjectResponse.from(project, myRole);
	}

	@Transactional(readOnly = true)
	public PageResponse<ProjectResponse> list(int page, int size) {
		UserPrincipal current = SecurityUtils.currentUser();
		Pageable pageable = PageResponse.toPageable(page, size);
		Page<Project> projects = accessService.isClubStaff(current)
				? projectRepository.findAllByOrderByUpdatedAtDesc(pageable)
				: projectRepository.findAllVisibleToMember(current.getId(), pageable);

		List<UUID> projectIds = projects.getContent().stream().map(Project::getId).toList();
		Map<UUID, ProjectRole> rolesByProject = projectIds.isEmpty()
				? Map.of()
				: projectMemberRepository.findByUserIdAndProjectIdIn(current.getId(), projectIds).stream()
						.collect(Collectors.toMap(ProjectMember::getProjectId, ProjectMember::getProjectRole, (a, b) -> a));

		return PageResponse.from(projects.map(p -> ProjectResponse.from(p, rolesByProject.get(p.getId()))));
	}

	@Transactional(readOnly = true)
	public ProjectResponse get(UUID projectId) {
		UserPrincipal current = SecurityUtils.currentUser();
		Project project = accessService.requireVisibleProject(projectId, current);
		return ProjectResponse.from(project, accessService.findRole(projectId, current.getId()).orElse(null));
	}

	@Transactional
	public ProjectResponse update(UUID projectId, UpdateProjectRequest request) {
		UserPrincipal current = SecurityUtils.currentUser();
		accessService.requireCanEdit(projectId, current);
		if (request.status() == ProjectStatus.ARCHIVE) {
			// L'archivage est réservé au bureau / admin tech, même si le chef peut éditer le projet.
			accessService.requireCanDeleteProject(current);
		}
		Project project = projectRepository.findById(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Projet introuvable"));

		if (request.name() != null && !request.name().isBlank()) {
			project.setName(request.name().trim());
		}
		if (request.description() != null) {
			project.setDescription(normalizeDescription(request.description()));
		}
		if (request.status() != null) {
			project.setStatus(request.status());
		}

		return ProjectResponse.from(project, accessService.findRole(projectId, current.getId()).orElse(null));
	}

	@Transactional(readOnly = true)
	public List<ProjectMemberResponse> listMembers(UUID projectId) {
		UserPrincipal current = SecurityUtils.currentUser();
		accessService.requireVisibleProject(projectId, current);
		return toMemberResponses(projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projectId));
	}

	@Transactional
	public List<ProjectMemberResponse> replaceMembers(UUID projectId, ReplaceMembersRequest request) {
		UserPrincipal current = SecurityUtils.currentUser();
		accessService.requireCanManageMembers(projectId, current);
		accessService.requireVisibleProject(projectId, current);
		// Verrou sur le projet : deux remplacements d'équipe concurrents s'exécutent l'un après l'autre
		// (sinon collision sur la clé (projet, utilisateur) après le delete + insert).
		projectRepository.findByIdForUpdate(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Projet introuvable"));

		List<ProjectMemberRequest> members = request.members() != null ? request.members() : List.of();
		validateMembers(members);

		List<ProjectMember> previous = projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projectId);
		Set<UUID> previousIds = previous.stream().map(ProjectMember::getUserId).collect(Collectors.toSet());
		Set<UUID> nextIds = members.stream().map(ProjectMemberRequest::userId).collect(Collectors.toSet());

		projectMemberRepository.deleteByProjectId(projectId);
		projectMemberRepository.flush();

		List<ProjectMember> saved = new ArrayList<>();
		for (ProjectMemberRequest member : members) {
			saved.add(projectMemberRepository.save(
					new ProjectMember(projectId, member.userId(), member.role())));
		}

		for (ProjectMemberRequest member : members) {
			if (!previousIds.contains(member.userId())) {
				User added = userRepository.findById(member.userId()).orElse(null);
				String name = added != null
						? added.getFirstName() + " " + added.getLastName()
						: "membre";
				activityService.recordMemberAdded(projectId, current.getId(), name, member.role());
			}
		}
		for (ProjectMember old : previous) {
			if (!nextIds.contains(old.getUserId())) {
				User removed = userRepository.findById(old.getUserId()).orElse(null);
				String name = removed != null
						? removed.getFirstName() + " " + removed.getLastName()
						: "membre";
				activityService.recordMemberRemoved(projectId, current.getId(), name);
			}
		}

		return toMemberResponses(saved);
	}

	@Transactional(readOnly = true)
	public List<ProjectActivityResponse> listActivity(UUID projectId) {
		return activityService.list(projectId);
	}

	@Transactional
	public InviteMemberResponse invite(UUID projectId, InviteMemberRequest request) {
		UserPrincipal current = SecurityUtils.currentUser();
		accessService.requireCanManageMembers(projectId, current);
		Project project = projectRepository.findById(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Projet introuvable"));

		String email = Emails.normalize(request.email());
		ProjectRole role = request.role() == ProjectRole.CHEF_PROJET
				? ProjectRole.CHEF_PROJET
				: ProjectRole.CONTRIBUTEUR;

		User existing = userRepository.findByEmailIgnoreCase(email).orElse(null);
		boolean added = false;
		UUID userId = null;

		if (existing != null) {
			if (!existing.isActive()) {
				throw new BadRequestException("Ce compte est inactif — impossible de l’ajouter");
			}
			userId = existing.getId();
			if (projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
				sendInviteAfterCommit(
						email,
						project.getName(),
						current.getUsername(),
						frontendBaseUrl + "/projects/" + projectId,
						true);
				return new InviteMemberResponse(
						email,
						true,
						false,
						true,
						userId,
						role,
						"Déjà membre — email de rappel envoyé");
			}
			if (role == ProjectRole.CHEF_PROJET) {
				demoteOtherChefs(projectId);
			}
			projectMemberRepository.save(new ProjectMember(projectId, userId, role));
			activityService.recordMemberAdded(
					projectId,
					current.getId(),
					existing.getFirstName() + " " + existing.getLastName(),
					role);
			added = true;
			sendInviteAfterCommit(
					email,
					project.getName(),
					current.getUsername(),
					frontendBaseUrl + "/projects/" + projectId,
					true);
			return new InviteMemberResponse(
					email,
					true,
					added,
					true,
					userId,
					role,
					"Membre ajouté et email envoyé");
		}

		sendInviteAfterCommit(
				email,
				project.getName(),
				current.getUsername(),
				frontendBaseUrl + "/register",
				false);
		return new InviteMemberResponse(
				email,
				false,
				false,
				true,
				null,
				role,
				"Aucun compte — invitation à s’inscrire envoyée");
	}

	/**
	 * Soft-delete by default (status ARCHIVE). {@code hard=true} permanently removes the
	 * project; related tasks/members/attachments cascade via FK.
	 */
	@Transactional
	public ProjectResponse archiveOrDelete(UUID projectId, boolean hard) {
		UserPrincipal current = SecurityUtils.currentUser();
		accessService.requireCanDeleteProject(current);
		Project project = projectRepository.findById(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Projet introuvable"));

		if (hard) {
			// Les lignes pièces jointes partent en cascade : on relève les clés avant, on supprime les blobs après commit.
			blobCleaner.deleteProjectBlobsAfterCommit(projectId);
			projectRepository.delete(project);
			return null;
		}

		project.setStatus(ProjectStatus.ARCHIVE);
		return ProjectResponse.from(project, accessService.findRole(projectId, current.getId()).orElse(null));
	}

	/** SMTP après commit, hors transaction : un serveur mail lent ou en panne n'annule plus l'invitation. */
	private void sendInviteAfterCommit(
			String toEmail, String projectName, String inviterName, String projectUrl, boolean accountExists) {
		afterCommitExecutor.run("project-invite-mail",
				() -> mailService.sendProjectInvite(toEmail, projectName, inviterName, projectUrl, accountExists));
	}

	private void demoteOtherChefs(UUID projectId) {
		for (ProjectMember member : projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projectId)) {
			if (member.getProjectRole() == ProjectRole.CHEF_PROJET) {
				member.setProjectRole(ProjectRole.CONTRIBUTEUR);
			}
		}
	}

	private void validateMembers(List<ProjectMemberRequest> members) {
		Set<UUID> seen = new HashSet<>();
		long chefCount = 0;
		for (ProjectMemberRequest member : members) {
			if (!seen.add(member.userId())) {
				throw new IllegalArgumentException("Membre en double dans l'équipe");
			}
			User user = userRepository.findById(member.userId())
					.orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
			if (!user.isActive()) {
				throw new IllegalArgumentException("Impossible d'ajouter un membre inactif");
			}
			if (member.role() == ProjectRole.CHEF_PROJET) {
				chefCount++;
			}
		}
		if (!members.isEmpty() && chefCount < 1) {
			throw new IllegalArgumentException("L'équipe doit avoir au moins un chef de projet");
		}
		if (chefCount > 1) {
			throw new IllegalArgumentException("Un seul chef de projet est autorisé");
		}
	}

	private List<ProjectMemberResponse> toMemberResponses(List<ProjectMember> members) {
		if (members.isEmpty()) {
			return List.of();
		}
		Set<UUID> userIds = members.stream().map(ProjectMember::getUserId).collect(Collectors.toSet());
		Map<UUID, User> users = userRepository.findAllById(userIds).stream()
				.collect(Collectors.toMap(User::getId, Function.identity()));

		return members.stream()
				.map(m -> {
					User user = users.get(m.getUserId());
					if (user == null) {
						throw new ResourceNotFoundException("Utilisateur introuvable");
					}
					return ProjectMemberResponse.from(m, user);
				})
				.toList();
	}

	private static String normalizeDescription(String description) {
		if (description == null || description.isBlank()) {
			return null;
		}
		return description.trim();
	}
}
