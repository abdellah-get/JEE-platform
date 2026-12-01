package ma.ensem.jee.platform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;

import ma.ensem.jee.platform.user.ClubRole;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

/**
 * Suite de compatibilité PostgreSQL réelle (Testcontainers). Exerce les requêtes JPQL à paramètres
 * nullables (filtres optionnels), la recherche LIKE et les exports, qui ne se comportent pas
 * forcément de la même façon sous H2. Ignorée automatiquement si Docker n'est pas disponible.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class PostgresCompatibilityTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

	private static final String PASSWORD = "Password123!";
	private static final AtomicInteger IP_COUNTER = new AtomicInteger(1);

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private UserRepository userRepository;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.apply(SecurityMockMvcConfigurers.springSecurity())
				.build();
	}

	@Test
	void optionalFiltersAndSearchWorkOnPostgres() throws Exception {
		String bureau = registerWithRole("bureau-pg@ensem.jee", ClubRole.BUREAU);
		String bureauId = userIdOf(bureau);
		String projectId = JsonPath.read(
				mockMvc.perform(post("/api/v1/projects")
						.header("Authorization", "Bearer " + bureau)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Projet Postgres ok\", \"status\": \"ACTIF\", \"chefUserId\": \"%s\" }"
								.formatted(bureauId))
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");
		mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"title\": \"Tâche pg\", \"status\": \"TODO\", \"priority\": \"HIGH\", \"assigneeId\": \"%s\" }"
						.formatted(bureauId))
				.with(newClientIp()))
				.andExpect(status().isCreated());

		// Filtres nullables : aucun filtre, puis tous les filtres renseignés.
		mockMvc.perform(get("/api/v1/me/tasks").header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/me/tasks?status=TODO&priority=HIGH&projectId=" + projectId)
				.header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/admin/audit").header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/admin/audit?action=LOGIN&actorId=" + bureauId
				+ "&from=2020-01-01&to=2030-01-01").header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/admin/workload").header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/admin/workload?projectId=" + projectId + "&priority=HIGH")
				.header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/admin/workload/export.csv").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/finance/summary").header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk());
		// LIKE : caractères joker dans la requête, insensible à la casse.
		mockMvc.perform(get("/api/v1/search").queryParam("q", "pg%_")
				.header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/search").queryParam("q", "PROJET")
				.header("Authorization", "Bearer " + bureau).with(newClientIp()))
				.andExpect(status().isOk());
	}

	// --- helpers -----------------------------------------------------------------

	private String registerWithRole(String email, ClubRole role) throws Exception {
		String unique = UUID.randomUUID().toString().substring(0, 8) + "-" + email;
		String json = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "email": "%s", "password": "%s", "firstName": "Pg", "lastName": "Test" }
						""".formatted(unique, PASSWORD))
				.with(newClientIp()))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		User user = userRepository.findByEmailIgnoreCase(unique).orElseThrow();
		user.setClubRole(role);
		userRepository.saveAndFlush(user);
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

	private RequestPostProcessor newClientIp() {
		int n = IP_COUNTER.getAndIncrement();
		String ip = "10.6." + ((n >> 8) & 255) + "." + (n & 255);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}
}
