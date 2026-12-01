package ma.ensem.jee.platform.crm;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import ma.ensem.jee.platform.user.ClubRole;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

@SpringBootTest
class CrmProjectAccessTest {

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
				.apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
				.build();
	}

	@Test
	void chefCannotLinkConfidentialLeadNorReadItsName() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-crm"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-crm"));
		String chefId = userIdOf(chef);
		String projectId = createProject(bureau, chefId, "Projet CRM");

		String leadId = JsonPath.read(
				mockMvc.perform(post("/api/v1/crm/leads")
						.header("Authorization", "Bearer " + bureau)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"companyName\": \"Acme Confidentiel\" }")
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");

		// Un chef ne peut pas créer une mission liée à un lead.
		mockMvc.perform(post("/api/v1/crm/missions")
				.header("Authorization", "Bearer " + chef)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "title": "Mission chef", "projectId": "%s", "leadId": "%s" }
						""".formatted(projectId, leadId))
				.with(newClientIp()))
				.andExpect(status().isForbidden());

		// Le bureau crée la mission liée ; le chef la voit sans identité du lead.
		String missionId = JsonPath.read(
				mockMvc.perform(post("/api/v1/crm/missions")
						.header("Authorization", "Bearer " + bureau)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "Mission bureau", "projectId": "%s", "leadId": "%s" }
								""".formatted(projectId, leadId))
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");

		mockMvc.perform(get("/api/v1/crm/missions/" + missionId)
				.header("Authorization", "Bearer " + chef)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Mission bureau"))
				.andExpect(jsonPath("$.leadId").value(nullValue()))
				.andExpect(content().string(not(containsString("Acme Confidentiel"))));
	}

	@Test
	void exChefLosesAccessToMissionOwnedInProject() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-exchef"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-exchef"));
		String successor = register(uniqueEmail("successor-exchef"));
		String chefId = userIdOf(chef);
		String successorId = userIdOf(successor);
		String projectId = createProject(bureau, chefId, "Projet ex-chef");

		String missionId = JsonPath.read(
				mockMvc.perform(post("/api/v1/crm/missions")
						.header("Authorization", "Bearer " + chef)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "Mission du chef", "projectId": "%s" }
								""".formatted(projectId))
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");

		mockMvc.perform(get("/api/v1/crm/missions/" + missionId)
				.header("Authorization", "Bearer " + chef)
				.with(newClientIp()))
				.andExpect(status().isOk());

		// Le bureau remplace le chef par un autre chef de projet.
		mockMvc.perform(put("/api/v1/projects/" + projectId + "/members")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "members": [ { "userId": "%s", "role": "CHEF_PROJET" } ] }
						""".formatted(successorId))
				.with(newClientIp()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/crm/missions/" + missionId)
				.header("Authorization", "Bearer " + chef)
				.with(newClientIp()))
				.andExpect(status().isNotFound());
	}

	@Test
	void chefCannotArchiveProjectViaPatch() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-archive"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-archive"));
		String projectId = createProject(bureau, userIdOf(chef), "Projet archive");

		mockMvc.perform(patch("/api/v1/projects/" + projectId)
				.header("Authorization", "Bearer " + chef)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"status\": \"ARCHIVE\" }")
				.with(newClientIp()))
				.andExpect(status().isForbidden());

		mockMvc.perform(patch("/api/v1/projects/" + projectId)
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"status\": \"ARCHIVE\" }")
				.with(newClientIp()))
				.andExpect(status().isOk());
	}

	// --- helpers -----------------------------------------------------------------

	private String createProject(String bureauToken, String chefId, String name) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/projects")
				.header("Authorization", "Bearer " + bureauToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "name": "%s", "status": "ACTIF", "chefUserId": "%s" }
						""".formatted(name, chefId))
				.with(newClientIp()))
				.andExpect(status().isCreated())
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private String registerWithRole(String email, ClubRole role) throws Exception {
		String token = register(email);
		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		user.setClubRole(role);
		userRepository.saveAndFlush(user);
		return token;
	}

	private String userIdOf(String token) throws Exception {
		String json = mockMvc.perform(get("/api/v1/me")
				.header("Authorization", "Bearer " + token)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$.userId");
	}

	private String register(String email) throws Exception {
		String json = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Test",
						  "lastName": "Crm"
						}
						""".formatted(email, PASSWORD))
				.with(newClientIp()))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$.accessToken");
	}

	private String uniqueEmail(String prefix) {
		return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@ensem.jee";
	}

	private RequestPostProcessor newClientIp() {
		int n = IP_COUNTER.getAndIncrement();
		String ip = "10.3." + ((n >> 8) & 255) + "." + (n & 255);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}
}
