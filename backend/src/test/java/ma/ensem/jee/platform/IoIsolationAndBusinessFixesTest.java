package ma.ensem.jee.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import ma.ensem.jee.platform.attachment.AttachmentStorage;
import ma.ensem.jee.platform.attachment.ProjectAttachmentRepository;
import ma.ensem.jee.platform.mail.MailService;
import ma.ensem.jee.platform.notification.DigestService;
import ma.ensem.jee.platform.notification.Notification;
import ma.ensem.jee.platform.notification.NotificationRepository;
import ma.ensem.jee.platform.notification.NotificationType;
import ma.ensem.jee.platform.user.ClubRole;
import ma.ensem.jee.platform.user.DigestFrequency;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

/** P13 #179 : E/S hors transaction, digest isolé, nettoyage des blobs et correctifs métier. */
@SpringBootTest
class IoIsolationAndBusinessFixesTest {

	private static final String PASSWORD = "Password123!";
	private static final AtomicInteger IP_COUNTER = new AtomicInteger(1);
	private static final Map<String, String> USER_IDS = new ConcurrentHashMap<>();

	@Autowired
	private WebApplicationContext context;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private NotificationRepository notificationRepository;
	@Autowired
	private ProjectAttachmentRepository attachmentRepository;
	@Autowired
	private AttachmentStorage storage;
	@Autowired
	private DigestService digestService;
	@Autowired
	private PlatformTransactionManager transactionManager;

	@MockitoBean
	private MailService mailService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.apply(SecurityMockMvcConfigurers.springSecurity())
				.build();
	}

	// --- SMTP hors transaction ---------------------------------------------------

	@Test
	void projectInviteSurvivesSmtpFailure() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-inv"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-inv"));
		String guestEmail = uniqueEmail("guest-inv");
		register(guestEmail);
		String projectId = createProject(bureau, userIdOf(chef), "Projet invitation SMTP");
		doThrow(new MailSendException("smtp down"))
				.when(mailService).sendProjectInvite(any(), any(), any(), any(), anyBoolean());

		mockMvc.perform(post("/api/v1/projects/" + projectId + "/invites")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"email\": \"%s\", \"role\": \"CONTRIBUTEUR\" }".formatted(guestEmail))
				.with(newClientIp()))
				.andExpect(status().isCreated());

		// Le membre est bien ajouté malgré l'échec de l'email (commit indépendant du SMTP).
		mockMvc.perform(get("/api/v1/projects/" + projectId + "/members")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	void forgotPasswordIgnoresSmtpFailure() throws Exception {
		String email = uniqueEmail("forgot");
		register(email);
		doThrow(new MailSendException("smtp down")).when(mailService).sendPasswordReset(any(), any());

		mockMvc.perform(post("/api/v1/auth/forgot-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"email\": \"%s\" }".formatted(email))
				.with(newClientIp()))
				.andExpect(status().is2xxSuccessful());
		verify(mailService).sendPasswordReset(eq(email), any());
	}

	// --- Digest isolé ------------------------------------------------------------

	@Test
	void digestFailureOnOneUserDoesNotAffectOthers() throws Exception {
		String failingEmail = uniqueEmail("digest-ko");
		String okEmail = uniqueEmail("digest-ok");
		register(failingEmail);
		register(okEmail);
		User failing = enableDigest(failingEmail);
		User ok = enableDigest(okEmail);
		notificationRepository.save(new Notification(failing.getId(), NotificationType.TASK_ASSIGNED, "T1", "b", "/x"));
		notificationRepository.save(new Notification(ok.getId(), NotificationType.TASK_ASSIGNED, "T2", "b", "/y"));
		doThrow(new MailSendException("smtp down"))
				.when(mailService).sendNotificationDigest(eq(failingEmail), any(), any());

		int sent = digestService.runDigest(true);

		assertThat(sent).isGreaterThanOrEqualTo(1);
		verify(mailService).sendNotificationDigest(eq(okEmail), any(), any());
		// Utilisateur en échec : réservation annulée, il sera retenté au prochain passage.
		assertThat(userRepository.findById(failing.getId()).orElseThrow().getLastDigestSentAt()).isNull();
		assertThat(userRepository.findById(ok.getId()).orElseThrow().getLastDigestSentAt()).isNotNull();
	}

	@Test
	void digestClaimIsAtomicSoNoDuplicateSend() {
		String email = uniqueEmail("digest-claim");
		try {
			register(email);
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
		User user = enableDigest(email);
		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		java.time.Instant now = java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

		int first = tx.execute(s -> userRepository.claimFirstDigest(user.getId(), now));
		int second = tx.execute(s -> userRepository.claimFirstDigest(user.getId(), now.plusSeconds(1)));

		assertThat(first).isEqualTo(1);
		assertThat(second).as("deuxième réservation concurrente refusée").isZero();
	}

	// --- Suppression des blobs ---------------------------------------------------

	@Test
	void hardDeleteProjectRemovesBlobsAfterCommit() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-blob"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-blob"));
		String projectId = createProject(bureau, userIdOf(chef), "Projet blobs");

		mockMvc.perform(multipart("/api/v1/projects/" + projectId + "/attachments")
				.file(new MockMultipartFile("file", "pv.pdf", "application/pdf", "%PDF-1.4\npv".getBytes()))
				.header("Authorization", "Bearer " + chef)
				.with(newClientIp()))
				.andExpect(status().isCreated());
		String key = attachmentRepository.findByProjectIdOrderByCreatedAtDesc(UUID.fromString(projectId))
				.get(0).getStorageKey();
		storage.open(key).close();

		mockMvc.perform(delete("/api/v1/projects/" + projectId + "?hard=true")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isNoContent());

		assertThatThrownBy(() -> storage.open(key).close()).isInstanceOf(IOException.class);
	}

	// --- Correctifs métier -------------------------------------------------------

	@Test
	void dashboardReturnsOpenTasksEvenWhenManyDoneTasksComeFirst() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-dash"), ClubRole.BUREAU);
		String bureauId = userIdOf(bureau);
		String projectId = createProject(bureau, bureauId, "Projet dashboard");
		for (int i = 0; i < 22; i++) {
			createTask(bureau, projectId, "done-" + i, "DONE", bureauId, LocalDate.now().minusDays(1));
		}
		createTask(bureau, projectId, "open-a", "TODO", bureauId, null);
		createTask(bureau, projectId, "open-b", "IN_PROGRESS", bureauId, null);

		mockMvc.perform(get("/api/v1/dashboard")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.myTasks.length()").value(2))
				.andExpect(jsonPath("$.myTasks[?(@.status == 'DONE')]").isEmpty());
	}

	@Test
	void financeSummaryCoversProjectsWithoutBudgetAndGroupsByCurrency() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-fin"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-fin"));
		String noBudgetProject = createProject(bureau, userIdOf(chef), "Sans budget");
		String eurProject = createProject(bureau, userIdOf(chef), "Budget EUR");

		String claimId = JsonPath.read(
				mockMvc.perform(post("/api/v1/finance/projects/" + noBudgetProject + "/expenses")
						.header("Authorization", "Bearer " + chef)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"category\": \"TRAVEL\", \"amountCents\": 5000, \"description\": \"Train\" }")
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");
		mockMvc.perform(patch("/api/v1/finance/expenses/" + claimId + "/decision")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"status\": \"APPROVED\" }")
				.with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/v1/finance/projects/" + eurProject + "/budget")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"amountCents\": 100000, \"currency\": \"EUR\" }")
				.with(newClientIp()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/finance/summary")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.budgets[?(@.projectId == '%s')].approvedExpensesCents"
						.formatted(noBudgetProject)).value(5000))
				.andExpect(jsonPath("$.budgets[?(@.projectId == '%s')].remainingCents"
						.formatted(noBudgetProject)).value(-5000))
				.andExpect(jsonPath("$.totalsByCurrency[?(@.currency == 'EUR')]").isNotEmpty())
				.andExpect(jsonPath("$.totalsByCurrency[?(@.currency == 'MAD')]").isNotEmpty());
	}

	@Test
	void financeRejectsAbsurdAmounts() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-max"), ClubRole.BUREAU);
		String projectId = createProject(bureau, userIdOf(bureau), "Projet montants");

		mockMvc.perform(put("/api/v1/finance/projects/" + projectId + "/budget")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"amountCents\": 9000000000000000000, \"currency\": \"MAD\" }")
				.with(newClientIp()))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/v1/finance/projects/" + projectId + "/expenses")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"category\": \"TRAVEL\", \"amountCents\": 9000000000000000000, \"description\": \"x\" }")
				.with(newClientIp()))
				.andExpect(status().isBadRequest());
	}

	@Test
	void doneTaskCanBeReopenedOnlyByChefOrStaff() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-reopen"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-reopen"));
		String contrib = register(uniqueEmail("contrib-reopen"));
		String chefId = userIdOf(chef);
		String projectId = createProject(bureau, chefId, "Projet reouverture");
		mockMvc.perform(put("/api/v1/projects/" + projectId + "/members")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "members": [
						  { "userId": "%s", "role": "CHEF_PROJET" },
						  { "userId": "%s", "role": "CONTRIBUTEUR" }
						] }
						""".formatted(chefId, userIdOf(contrib)))
				.with(newClientIp()))
				.andExpect(status().isOk());

		String taskA = createTask(bureau, projectId, "tache-a", "DONE", null, null);
		String taskB = createTask(bureau, projectId, "tache-b", "DONE", null, null);

		// Un contributeur ne peut ni rouvrir ni éditer une tâche terminée.
		patchTask(contrib, taskA, "{ \"status\": \"TODO\" }").andExpect(status().isConflict());
		// Un chef ne peut pas éditer une tâche terminée sans la rouvrir.
		patchTask(chef, taskA, "{ \"title\": \"autre\" }").andExpect(status().isConflict());
		// Chef de projet et bureau peuvent rouvrir.
		patchTask(chef, taskA, "{ \"status\": \"TODO\" }")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("TODO"));
		patchTask(bureau, taskB, "{ \"status\": \"IN_PROGRESS\" }")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"));
	}

	// --- helpers -----------------------------------------------------------------

	private org.springframework.test.web.servlet.ResultActions patchTask(String token, String taskId, String body)
			throws Exception {
		return mockMvc.perform(patch("/api/v1/tasks/" + taskId)
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(newClientIp()));
	}

	private String createTask(
			String token, String projectId, String title, String status, String assigneeId, LocalDate dueDate)
			throws Exception {
		StringBuilder json = new StringBuilder("{ \"title\": \"" + title + "\", \"status\": \"" + status + "\"");
		if (assigneeId != null) {
			json.append(", \"assigneeId\": \"").append(assigneeId).append('"');
		}
		if (dueDate != null) {
			json.append(", \"dueDate\": \"").append(dueDate).append('"');
		}
		json.append(" }");
		return JsonPath.read(
				mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.toString())
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");
	}

	private User enableDigest(String email) {
		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		user.setEmailDigestEnabled(true);
		user.setDigestFrequency(DigestFrequency.DAILY);
		user.setLastDigestSentAt(null);
		return userRepository.saveAndFlush(user);
	}

	private String createProject(String bureauToken, String chefId, String name) throws Exception {
		return JsonPath.read(
				mockMvc.perform(post("/api/v1/projects")
						.header("Authorization", "Bearer " + bureauToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"%s\", \"status\": \"ACTIF\", \"chefUserId\": \"%s\" }"
								.formatted(name, chefId))
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");
	}

	private String registerWithRole(String email, ClubRole role) throws Exception {
		String token = register(email);
		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		user.setClubRole(role);
		userRepository.saveAndFlush(user);
		return token;
	}

	private String userIdOf(String token) {
		return USER_IDS.get(token);
	}

	private String register(String email) throws Exception {
		String json = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Test",
						  "lastName": "Isolation"
						}
						""".formatted(email, PASSWORD))
				.with(newClientIp()))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(json, "$.accessToken");
		USER_IDS.put(token, JsonPath.read(json, "$.userId"));
		return token;
	}

	private String uniqueEmail(String prefix) {
		return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@ensem.jee";
	}

	private RequestPostProcessor newClientIp() {
		int n = IP_COUNTER.getAndIncrement();
		String ip = "10.5." + ((n >> 8) & 255) + "." + (n & 255);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}
}
