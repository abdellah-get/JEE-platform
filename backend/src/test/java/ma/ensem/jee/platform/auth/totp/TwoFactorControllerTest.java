package ma.ensem.jee.platform.auth.totp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

import ma.ensem.jee.platform.user.User;
import ma.ensem.jee.platform.user.UserRepository;

@SpringBootTest
class TwoFactorControllerTest {

	private static final String PASSWORD = "Password123!";

	/** Codes de secours du dernier {@link #enableTwoFactor} appelé. */
	private List<String> lastRecoveryCodes;

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private TotpService totpService;

	private MockMvc mockMvc;

	/** Chaque requête vient d'une IP distincte : le rate-limit 2FA ne doit pas masquer les règles testées. */
	private final AtomicInteger ipCounter = new AtomicInteger(1);

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
				.build();
	}

	@Test
	void totpCodeCannotBeReplayedAfterLogin() throws Exception {
		String email = uniqueEmail("replay");
		String access = register(email);
		String secret = enableTwoFactor(access);

		// L'activation a consommé le pas courant : on se connecte avec le pas suivant.
		String code = totpService.codeForStep(secret, currentStep() + 1);
		String preAuth = login(email);
		verify(preAuth, code).andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").exists());

		String preAuthAgain = login(email);
		verify(preAuthAgain, code).andExpect(status().isUnauthorized());
	}

	@Test
	void recoveryCodeCanBeSpentOnlyOnceUnderConcurrency() throws Exception {
		String email = uniqueEmail("recovery-race");
		String access = register(email);
		enableTwoFactor(access);
		String recoveryCode = lastRecoveryCodes.get(0);
		String preAuth = login(email);

		int threads = 5;
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<Integer>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				RequestPostProcessor ip = newClientIp();
				results.add(pool.submit((Callable<Integer>) () -> {
					start.await();
					return mockMvc.perform(post("/api/v1/auth/2fa/verify")
							.contentType(MediaType.APPLICATION_JSON)
							.content(verifyBody(preAuth, recoveryCode))
							.with(ip))
							.andReturn().getResponse().getStatus();
				}));
			}
			start.countDown();

			AtomicInteger ok = new AtomicInteger();
			AtomicInteger rejected = new AtomicInteger();
			for (Future<Integer> result : results) {
				int status = result.get();
				if (status == 200) {
					ok.incrementAndGet();
				}
				else if (status == 401) {
					rejected.incrementAndGet();
				}
			}
			assertThat(ok.get()).as("codes de secours consommés").isEqualTo(1);
			assertThat(rejected.get()).isEqualTo(threads - 1);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void disableAcceptsRecoveryCodeTypedWithSpace() throws Exception {
		String email = uniqueEmail("disable-space");
		String access = register(email);
		enableTwoFactor(access);
		String code = lastRecoveryCodes.get(1);
		String spaced = code.substring(0, 4) + " " + code.substring(4);

		mockMvc.perform(delete("/api/v1/me/2fa")
				.header("Authorization", "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"code\": \"" + spaced + "\" }")
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(false));

		assertThat(userRepository.findByEmailIgnoreCase(email).orElseThrow().isTotpEnabled()).isFalse();
	}

	@Test
	void totpSecretIsEncryptedAtRestAndStillUsable() throws Exception {
		String email = uniqueEmail("at-rest");
		String access = register(email);
		String secret = enableTwoFactor(access);

		User stored = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		assertThat(stored.getTotpSecret()).startsWith("v1:").doesNotContain(secret);

		String preAuth = login(email);
		verify(preAuth, totpService.codeForStep(secret, currentStep() + 1))
				.andExpect(status().isOk());
	}

	@Test
	void legacyPlaintextSecretIsReencryptedOnSuccessfulLogin() throws Exception {
		String email = uniqueEmail("legacy");
		String access = register(email);
		String secret = enableTwoFactor(access);

		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		user.setTotpSecret(secret);
		userRepository.saveAndFlush(user);

		String preAuth = login(email);
		verify(preAuth, totpService.codeForStep(secret, currentStep() + 1))
				.andExpect(status().isOk());

		User migrated = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		assertThat(migrated.getTotpSecret()).startsWith("v1:");
	}

	// --- helpers -----------------------------------------------------------------

	/** Active la 2FA et retourne le secret brut ; garde les codes de secours dans {@link #lastRecoveryCodes}. */
	private String enableTwoFactor(String access) throws Exception {
		String setupJson = mockMvc.perform(post("/api/v1/me/2fa/setup")
				.header("Authorization", "Bearer " + access)
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String secret = JsonPath.read(setupJson, "$.secret");
		lastRecoveryCodes = JsonPath.read(setupJson, "$.recoveryCodes");

		mockMvc.perform(post("/api/v1/me/2fa/confirm")
				.header("Authorization", "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"code\": \"" + totpService.codeForStep(secret, currentStep()) + "\" }")
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(true));
		return secret;
	}

	private String register(String email) throws Exception {
		String json = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Test",
						  "lastName": "TwoFactor"
						}
						""".formatted(email, PASSWORD))
				.with(newClientIp()))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$.accessToken");
	}

	private String login(String email) throws Exception {
		String json = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"email\": \"%s\", \"password\": \"%s\" }".formatted(email, PASSWORD))
				.with(newClientIp()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.requiresTwoFactor").value(true))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$.preAuthToken");
	}

	private org.springframework.test.web.servlet.ResultActions verify(String preAuth, String code) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/2fa/verify")
				.contentType(MediaType.APPLICATION_JSON)
				.content(verifyBody(preAuth, code))
				.with(newClientIp()));
	}

	private static String verifyBody(String preAuth, String code) {
		return "{ \"preAuthToken\": \"%s\", \"code\": \"%s\" }".formatted(preAuth, code);
	}

	private static long currentStep() {
		return Instant.now().getEpochSecond() / 30;
	}

	private String uniqueEmail(String prefix) {
		return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@ensem.jee";
	}

	private RequestPostProcessor newClientIp() {
		int n = ipCounter.getAndIncrement();
		String ip = "10." + ((n >> 16) & 255) + "." + ((n >> 8) & 255) + "." + (n & 255);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}
}
