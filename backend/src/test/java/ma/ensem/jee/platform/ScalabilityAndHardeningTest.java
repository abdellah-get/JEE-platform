package ma.ensem.jee.platform;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import ma.ensem.jee.platform.user.ClubRole;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

/**
 * P13 #182 : N+1, filtres optionnels, injection CSV / LIKE, pièces jointes, flux SSE et couverture
 * Audit / Workload / CRM.
 */
@SpringBootTest
class ScalabilityAndHardeningTest {

	private static final String PASSWORD = "Password123!";
	private static final AtomicInteger IP_COUNTER = new AtomicInteger(1);

	@Autowired
	private WebApplicationContext context;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private EntityManagerFactory entityManagerFactory;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.apply(SecurityMockMvcConfigurers.springSecurity())
				.build();
	}

	// --- Filtres optionnels (audit, tâches) -----------------------------------------

	@Test
	void auditFiltersApplyOnlyWhenProvided() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-audit"), ClubRole.BUREAU);
		String bureauId = userIdOf(bureau);

		mockMvc.perform(get("/api/v1/admin/audit").header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/admin/audit").queryParam("action", "ACTION_INEXISTANTE_XYZ")
				.header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(0));
		mockMvc.perform(get("/api/v1/admin/audit").queryParam("actorId", bureauId)
				.queryParam("from", "2000-01-01").queryParam("to", "2999-12-31")
				.header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
	}

	// --- Injection de formules CSV ----------------------------------------------------

	@Test
	void csvExportsNeutraliseFormulaCells() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-csv"), ClubRole.BUREAU);
		String bureauId = userIdOf(bureau);
		String projectId = createProject(bureau, bureauId, "=1+1");
		mockMvc.perform(put("/api/v1/finance/projects/" + projectId + "/budget")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"amountCents\": 1000, \"currency\": \"MAD\" }")
				.with(newClientIp()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/finance/export.csv").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(",'=1+1,")));
		mockMvc.perform(get("/api/v1/dashboard/export.csv").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(",'=1+1,")));
	}

	@Test
	void workloadCsvIsBureauOnlyAndSafe() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-wl"), ClubRole.BUREAU);
		String contrib = register(uniqueEmail("contrib-wl"));

		mockMvc.perform(get("/api/v1/admin/workload").header("Authorization", "Bearer " + contrib)
				.with(newClientIp()))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/workload/export.csv").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("user_id,first_name,last_name,email")));
	}

	// --- LIKE : jokers échappés --------------------------------------------------------

	@Test
	void searchTreatsWildcardsAsLiteralCharacters() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-like"), ClubRole.BUREAU);
		String bureauId = userIdOf(bureau);
		String projectId = createProject(bureau, bureauId, "Projet recherche");
		mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"title\": \"Tache ordinaire\", \"status\": \"TODO\" }")
				.with(newClientIp()))
				.andExpect(status().isCreated());

		// Sans échappement, « %_ » ramènerait toutes les tâches.
		mockMvc.perform(get("/api/v1/search").queryParam("q", "%_").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.results[?(@.type == 'TASK')]").isEmpty());
		mockMvc.perform(get("/api/v1/search").queryParam("q", "ORDINAIRE").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.results[?(@.type == 'TASK')]").isNotEmpty());
	}

	// --- Pièces jointes : contenu actif refusé ----------------------------------------

	@Test
	void attachmentsRejectActiveContentTypes() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-att"), ClubRole.BUREAU);
		String projectId = createProject(bureau, userIdOf(bureau), "Projet pieces jointes");
		String url = "/api/v1/projects/" + projectId + "/attachments";

		upload(bureau, url, "logo.svg", "image/svg+xml", "<svg xmlns='http://www.w3.org/2000/svg'/>")
				.andExpect(status().isBadRequest());
		upload(bureau, url, "page.html", "text/html", "<p>bonjour</p>")
				.andExpect(status().isBadRequest());
		upload(bureau, url, "tool.jar", "application/java-archive", "PK\u0003\u0004contenu")
				.andExpect(status().isBadRequest());
		// Balisage SVG déguisé en .txt : détecté par contenu, donc refusé.
		upload(bureau, url, "notes.txt", "text/plain", "<svg onload='alert(1)'></svg>")
				.andExpect(status().isBadRequest());
		upload(bureau, url, "notes.txt", "text/plain", "Compte rendu de la réunion")
				.andExpect(status().isCreated());
	}

	// --- Notifications en lot / requêtes constantes -----------------------------------

	@Test
	void pinnedEventNotifiesMembersAndUpdatesUnreadCount() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-pin"), ClubRole.BUREAU);
		String member = register(uniqueEmail("member-pin"));
		long before = unreadCount(member);

		mockMvc.perform(post("/api/v1/events")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"title\": \"AG épinglée\", \"description\": \"Présence demandée\", "
						+ "\"startsAt\": \"2030-01-10T10:00:00Z\", \"pinned\": true }")
				.with(newClientIp()))
				.andExpect(status().isCreated());

		assertUnread(member, before + 1);
	}

	@Test
	void eventListQueryCountDoesNotGrowWithNumberOfEvents() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-n1"), ClubRole.BUREAU);
		String member = register(uniqueEmail("member-n1"));
		createEvent(bureau);

		long queriesWithOne = listEventsQueries(member);

		for (int i = 0; i < 5; i++) {
			String eventId = createEvent(bureau);
			mockMvc.perform(put("/api/v1/events/" + eventId + "/rsvp")
					.header("Authorization", "Bearer " + member)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{ \"status\": \"GOING\" }")
					.with(newClientIp()))
					.andExpect(status().isOk());
		}

		long queriesWithSix = listEventsQueries(member);
		// Avant : +3 requêtes par événement (présents / peut-être / absents). Après : nombre constant.
		org.assertj.core.api.Assertions.assertThat(queriesWithSix).isEqualTo(queriesWithOne);
	}

	// --- SSE et CRM ------------------------------------------------------------------

	@Test
	void notificationStreamOpensAndCrmIsReadableByBureau() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-sse"), ClubRole.BUREAU);
		mockMvc.perform(get("/api/v1/notifications/stream").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(request().asyncStarted());
		mockMvc.perform(get("/api/v1/crm/leads").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk());
	}

	// --- helpers -----------------------------------------------------------------------

	private long listEventsQueries(String token) throws Exception {
		SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
		sessionFactory.getStatistics().clear();
		mockMvc.perform(get("/api/v1/events?size=50").header("Authorization", "Bearer " + token)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(org.hamcrest.Matchers.greaterThan(0)));
		return sessionFactory.getStatistics().getPrepareStatementCount();
	}

	private long unreadCount(String token) throws Exception {
		String json = mockMvc.perform(get("/api/v1/notifications/unread-count")
				.header("Authorization", "Bearer " + token)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(json, "$.count")).longValue();
	}

	private void assertUnread(String token, long expected) throws Exception {
		mockMvc.perform(get("/api/v1/notifications/unread-count")
				.header("Authorization", "Bearer " + token)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.count").value(expected));
	}

	private org.springframework.test.web.servlet.ResultActions upload(
			String token, String url, String name, String contentType, String body) throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", name, contentType, body.getBytes());
		return mockMvc.perform(multipart(url)
				.file(file)
				.header("Authorization", "Bearer " + token)
				.with(newClientIp()));
	}

	private String createEvent(String token) throws Exception {
		return JsonPath.read(
				mockMvc.perform(post("/api/v1/events")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"title\": \"Evenement\", \"description\": \"Desc\", "
								+ "\"startsAt\": \"2030-02-01T10:00:00Z\" }")
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");
	}

	private String createProject(String bureauToken, String chefId, String name) throws Exception {
		return JsonPath.read(
				mockMvc.perform(post("/api/v1/projects")
						.header("Authorization", "Bearer " + bureauToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"%s\", \"status\": \"ACTIF\", \"chefUserId\": \"%s\" }"
								.formatted(name.replace("\"", "\\\""), chefId))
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

	private String register(String email) throws Exception {
		String json = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "email": "%s", "password": "%s", "firstName": "Scal", "lastName": "Hard" }
						""".formatted(email, PASSWORD))
				.with(newClientIp()))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$.accessToken");
	}

	private String userIdOf(String token) throws Exception {
		return JsonPath.read(
				mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token)
						.with(newClientIp()))
						.andExpect(status().isOk())
						.andReturn().getResponse().getContentAsString(),
				"$.userId");
	}

	private String uniqueEmail(String prefix) {
		return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@ensem.jee";
	}

	private RequestPostProcessor newClientIp() {
		int n = IP_COUNTER.getAndIncrement();
		String ip = "10.7." + ((n >> 8) & 255) + "." + (n & 255);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}
}
