package ma.ensem.jee.platform.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import ma.ensem.jee.platform.auth.RefreshToken;
import ma.ensem.jee.platform.auth.RefreshTokenRepository;

@SpringBootTest
class AdminTechProtectionTest {

	private static final String PASSWORD = "Password123!";

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
				.build();
	}

	@Test
	void bureauCannotDeactivateAdminTech() throws Exception {
		String adminEmail = uniqueEmail("admin-protected");
		String adminId = userIdOf(register(adminEmail), adminEmail);
		setRole(adminEmail, ClubRole.ADMIN_TECH);
		String bureauToken = registerWithRole(uniqueEmail("bureau-deact"), ClubRole.BUREAU);

		mockMvc.perform(patch("/api/v1/admin/users/" + adminId + "/active")
				.header("Authorization", "Bearer " + bureauToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"active\": false }")
				.with(newClientIp()))
				.andExpect(status().isForbidden());

		assertThat(userRepository.findByEmailIgnoreCase(adminEmail).orElseThrow().isActive()).isTrue();
	}

	@Test
	void bureauCannotRejectAdminTechMembership() throws Exception {
		String adminEmail = uniqueEmail("admin-reject");
		String adminId = userIdOf(register(adminEmail), adminEmail);
		setRole(adminEmail, ClubRole.ADMIN_TECH);
		String bureauToken = registerWithRole(uniqueEmail("bureau-reject"), ClubRole.BUREAU);

		mockMvc.perform(patch("/api/v1/admin/users/" + adminId + "/membership")
				.header("Authorization", "Bearer " + bureauToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"decision\": \"REJECT\" }")
				.with(newClientIp()))
				.andExpect(status().isForbidden());

		assertThat(userRepository.findByEmailIgnoreCase(adminEmail).orElseThrow().isActive()).isTrue();
	}

	@Test
	void deactivationRevokesAllRefreshTokensOfTheUser() throws Exception {
		String memberEmail = uniqueEmail("member-revoke");
		String memberToken = register(memberEmail);
		String memberId = userIdOf(memberToken, memberEmail);
		assertThat(activeRefreshTokens(memberId)).isPositive();

		String bureauToken = registerWithRole(uniqueEmail("bureau-revoke"), ClubRole.BUREAU);
		mockMvc.perform(patch("/api/v1/admin/users/" + memberId + "/active")
				.header("Authorization", "Bearer " + bureauToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"active\": false }")
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(false));

		assertThat(activeRefreshTokens(memberId)).isZero();
	}

	// --- helpers -----------------------------------------------------------------

	private long activeRefreshTokens(String userId) {
		UUID id = UUID.fromString(userId);
		return refreshTokenRepository.findAll().stream()
				.filter(t -> t.getUser().getId().equals(id))
				.filter(t -> !t.isRevoked())
				.count();
	}

	private String registerWithRole(String email, ClubRole role) throws Exception {
		String token = register(email);
		setRole(email, role);
		return token;
	}

	private void setRole(String email, ClubRole role) {
		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		user.setClubRole(role);
		userRepository.saveAndFlush(user);
	}

	private String userIdOf(String token, String email) throws Exception {
		return userRepository.findByEmailIgnoreCase(email).orElseThrow().getId().toString();
	}

	private String register(String email) throws Exception {
		String json = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Test",
						  "lastName": "Rbac"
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

	private static final AtomicInteger IP_COUNTER = new AtomicInteger(1);

	private RequestPostProcessor newClientIp() {
		int n = IP_COUNTER.getAndIncrement();
		String ip = "10.2." + ((n >> 8) & 255) + "." + (n & 255);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}
}
