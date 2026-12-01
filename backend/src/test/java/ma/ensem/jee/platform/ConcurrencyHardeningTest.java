package ma.ensem.jee.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import ma.ensem.jee.platform.recruitment.RecruitmentBackfillRunner;
import ma.ensem.jee.platform.recruitment.RecruitmentEntryRepository;
import ma.ensem.jee.platform.user.ClubRole;
import ma.ensem.jee.platform.user.MembershipStatus;
import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

/**
 * Accès concurrents sur RSVP, équipe projet, budget et notes de frais : aucune erreur 5xx/409
 * inattendue, aucune double décision.
 */
@SpringBootTest
class ConcurrencyHardeningTest {

	private static final String PASSWORD = "Password123!";
	private static final int THREADS = 6;
	private static final AtomicInteger IP_COUNTER = new AtomicInteger(1);

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RecruitmentEntryRepository recruitmentEntryRepository;

	@Autowired
	private RecruitmentBackfillRunner backfillRunner;

	private static final Map<String, String> USER_IDS = new ConcurrentHashMap<>();

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
				.build();
	}

	@Test
	void concurrentRsvpsFromSameMemberNeverFailAndKeepSingleRow() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-rsvp"), ClubRole.BUREAU);
		String member = register(uniqueEmail("member-rsvp"));
		Instant starts = Instant.now().plus(2, ChronoUnit.DAYS);
		String eventId = JsonPath.read(
				mockMvc.perform(post("/api/v1/events")
						.header("Authorization", "Bearer " + bureau)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"title\": \"Concurrence RSVP\", \"description\": \"Test\", \"startsAt\": \"%s\" }".formatted(starts))
						.with(newClientIp()))
						.andExpect(status().isCreated())
						.andReturn().getResponse().getContentAsString(),
				"$.id");

		String[] statuses = { "GOING", "MAYBE", "DECLINED" };
		List<Integer> results = runConcurrently(THREADS, i -> mockMvc.perform(put("/api/v1/events/" + eventId + "/rsvp")
				.header("Authorization", "Bearer " + member)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"status\": \"" + statuses[i % statuses.length] + "\" }")
				.with(newClientIp()))
				.andReturn().getResponse().getStatus());

		assertThat(results).as("statuts HTTP").containsOnly(200);
		mockMvc.perform(get("/api/v1/events/" + eventId + "/rsvps")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void concurrentBudgetUpsertsAllSucceed() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-budget"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-budget"));
		String projectId = createProject(bureau, userIdOf(chef), "Projet budget concurrent");

		List<Integer> results = runConcurrently(THREADS, i -> mockMvc.perform(
				put("/api/v1/finance/projects/" + projectId + "/budget")
						.header("Authorization", "Bearer " + bureau)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"amountCents\": " + (1000 + i) + ", \"currency\": \"MAD\" }")
						.with(newClientIp()))
				.andReturn().getResponse().getStatus());

		assertThat(results).as("statuts HTTP").containsOnly(200);
		mockMvc.perform(get("/api/v1/finance/projects/" + projectId + "/budget")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currency").value("MAD"));
	}

	@Test
	void concurrentTeamReplacementsAllSucceed() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-team"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-team"));
		String contrib = register(uniqueEmail("contrib-team"));
		String chefId = userIdOf(chef);
		String contribId = userIdOf(contrib);
		String projectId = createProject(bureau, chefId, "Projet equipe concurrent");

		String body = """
				{ "members": [
				  { "userId": "%s", "role": "CHEF_PROJET" },
				  { "userId": "%s", "role": "CONTRIBUTEUR" }
				] }
				""".formatted(chefId, contribId);
		List<Integer> results = runConcurrently(THREADS, i -> mockMvc.perform(
				put("/api/v1/projects/" + projectId + "/members")
						.header("Authorization", "Bearer " + bureau)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body)
						.with(newClientIp()))
				.andReturn().getResponse().getStatus());

		assertThat(results).as("statuts HTTP").containsOnly(200);
		mockMvc.perform(get("/api/v1/projects/" + projectId + "/members")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	void concurrentDecisionsOnOneExpenseLetExactlyOnePass() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-expense"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-expense"));
		String projectId = createProject(bureau, userIdOf(chef), "Projet note de frais");
		String claimId = createExpense(chef, projectId);

		String[] decisions = { "APPROVED", "REJECTED" };
		List<Integer> results = runConcurrently(THREADS, i -> mockMvc.perform(
				patch("/api/v1/finance/expenses/" + claimId + "/decision")
						.header("Authorization", "Bearer " + bureau)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"status\": \"" + decisions[i % decisions.length] + "\" }")
						.with(newClientIp()))
				.andReturn().getResponse().getStatus());

		assertThat(results.stream().filter(s -> s == 200).count()).as("décisions acceptées").isEqualTo(1);
		assertThat(results.stream().filter(s -> s == 400).count()).isEqualTo(THREADS - 1);
	}

	@Test
	void submitterCannotDecideOwnExpense() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-self"), ClubRole.BUREAU);
		String chef = register(uniqueEmail("chef-self"));
		String projectId = createProject(bureau, userIdOf(chef), "Projet auto-approbation");
		String claimId = createExpense(bureau, projectId);

		mockMvc.perform(patch("/api/v1/finance/expenses/" + claimId + "/decision")
				.header("Authorization", "Bearer " + bureau)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"status\": \"APPROVED\" }")
				.with(newClientIp()))
				.andExpect(status().isForbidden());
	}

	@Test
	void pipelineReadDoesNotWriteAndStartupBackfillCreatesMissingEntries() throws Exception {
		String bureau = registerWithRole(uniqueEmail("bureau-pipeline"), ClubRole.BUREAU);
		String pendingEmail = uniqueEmail("pending-pipeline");
		register(pendingEmail);
		User pending = userRepository.findByEmailIgnoreCase(pendingEmail).orElseThrow();
		pending.setMembershipStatus(MembershipStatus.PENDING);
		userRepository.saveAndFlush(pending);
		recruitmentEntryRepository.findByUserId(pending.getId()).ifPresent(recruitmentEntryRepository::delete);
		assertThat(recruitmentEntryRepository.existsByUserId(pending.getId())).isFalse();

		// Lecture seule : le GET ne crée plus de candidature.
		mockMvc.perform(get("/api/v1/recruitment/pipeline")
				.header("Authorization", "Bearer " + bureau)
				.with(newClientIp()))
				.andExpect(status().isOk());
		assertThat(recruitmentEntryRepository.existsByUserId(pending.getId())).isFalse();

		// Le rattrapage de démarrage crée l'entrée, et reste idempotent.
		backfillRunner.run(new DefaultApplicationArguments());
		backfillRunner.run(new DefaultApplicationArguments());
		assertThat(recruitmentEntryRepository.existsByUserId(pending.getId())).isTrue();
	}

	// --- helpers -----------------------------------------------------------------

	@FunctionalInterface
	private interface IndexedRequest {
		int call(int index) throws Exception;
	}

	private List<Integer> runConcurrently(int threads, IndexedRequest request) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<Integer>> futures = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				int index = i;
				futures.add(pool.submit((Callable<Integer>) () -> {
					start.await();
					return request.call(index);
				}));
			}
			start.countDown();
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> future : futures) {
				statuses.add(future.get());
			}
			return statuses;
		}
		finally {
			pool.shutdownNow();
		}
	}

	private String createExpense(String token, String projectId) throws Exception {
		return JsonPath.read(
				mockMvc.perform(post("/api/v1/finance/projects/" + projectId + "/expenses")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"category\": \"TRAVEL\", \"amountCents\": 1000, \"description\": \"Train\" }")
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
						  "lastName": "Concurrence"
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
		String ip = "10.4." + ((n >> 8) & 255) + "." + (n & 255);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}
}
