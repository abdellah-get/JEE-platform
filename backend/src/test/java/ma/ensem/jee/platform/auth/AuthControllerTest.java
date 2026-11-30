package ma.ensem.jee.platform.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.Cookie;

@SpringBootTest
class AuthControllerTest {

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private ma.ensem.jee.platform.mail.LoggingMailService loggingMailService;

	@Autowired
	private AuthService authService;

	@Autowired
	private ma.ensem.jee.platform.notification.NotificationSseHub notificationSseHub;

	private MockMvc mockMvc;

	@PostConstruct
	void setUp() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(
				org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
	}

	private static MockHttpServletRequestBuilder cookieAuthPost(String path, String refreshCookie) {
		return post(path)
				.header(AuthCookieCsrfFilter.CSRF_HEADER, AuthCookieCsrfFilter.CSRF_HEADER_VALUE)
				.cookie(new Cookie(AuthService.REFRESH_COOKIE, refreshCookie));
	}

	@Test
	void healthIsPublic() throws Exception {
		mockMvc.perform(get("/api/v1/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.db").value("UP"))
				.andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
				.andExpect(header().string("X-Frame-Options", "DENY"));
	}

	@Test
	void registerLoginRefreshAndProtectedFlow() throws Exception {
		String email = "auth.test@ensem.jee";
		String password = "Password123!";

		mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Sara",
						  "lastName": "Alaoui"
						}
						""".formatted(email, password)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.pendingApproval").value(false))
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.clubRole").value("MEMBRE"));

		MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s"
						}
						""".formatted(email, password)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andReturn();

		String accessToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
		String refreshCookie = login.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		mockMvc.perform(get("/api/v1/health")
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk());

		MvcResult refreshed = mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", refreshCookie))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andReturn();

		String rotatedCookie = refreshed.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();
		org.assertj.core.api.Assertions.assertThat(rotatedCookie).isNotEqualTo(refreshCookie);

		// Previous refresh token is revoked after rotation
		mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", refreshCookie))
				.andExpect(status().isUnauthorized());

		// Reuse also revoked the rotated session — login again for logout coverage
		MvcResult loginAgain = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s"
						}
						""".formatted(email, password)))
				.andExpect(status().isOk())
				.andReturn();
		String logoutCookie = loginAgain.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		mockMvc.perform(cookieAuthPost("/api/v1/auth/logout", logoutCookie))
				.andExpect(status().isNoContent());

		// Logout revokes the current refresh token
		mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", logoutCookie))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "wrong-password"
						}
						""".formatted(email)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void refreshReuseRevokesAllSessionsForUser() throws Exception {
		String email = "reuse.test@ensem.jee";
		String password = "Password123!";

		mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Reuse",
						  "lastName": "Guard"
						}
						""".formatted(email, password)))
				.andExpect(status().isCreated());

		MvcResult loginA = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s"
						}
						""".formatted(email, password)))
				.andExpect(status().isOk())
				.andReturn();
		String cookieA = loginA.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		MvcResult loginB = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s"
						}
						""".formatted(email, password)))
				.andExpect(status().isOk())
				.andReturn();
		String cookieB = loginB.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		MvcResult rotated = mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", cookieA))
				.andExpect(status().isOk())
				.andReturn();
		String cookieA2 = rotated.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		// Replay of rotated token → family revoke
		mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", cookieA))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", cookieA2))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", cookieB))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void refreshAndLogoutRequireCsrfHeader() throws Exception {
		String email = "csrf.test@ensem.jee";
		String password = "Password123!";

		MvcResult register = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Csrf",
						  "lastName": "Guard"
						}
						""".formatted(email, password)))
				.andExpect(status().isCreated())
				.andReturn();

		String refreshCookie = register.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		mockMvc.perform(post("/api/v1/auth/refresh")
				.cookie(new Cookie(AuthService.REFRESH_COOKIE, refreshCookie)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("Requête refusée (protection CSRF). Recharge la page."));

		mockMvc.perform(post("/api/v1/auth/logout")
				.cookie(new Cookie(AuthService.REFRESH_COOKIE, refreshCookie)))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/v1/auth/refresh")
				.header(AuthCookieCsrfFilter.CSRF_HEADER, AuthCookieCsrfFilter.CSRF_HEADER_VALUE)
				.header("Origin", "https://evil.example")
				.cookie(new Cookie(AuthService.REFRESH_COOKIE, refreshCookie)))
				.andExpect(status().isForbidden());

		mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", refreshCookie)
				.header("Origin", "http://localhost:3000"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty());
	}

	@Test
	void forgotAndResetPasswordFlow() throws Exception {
		String email = "reset.test@ensem.jee";
		String oldPassword = "Password123!";
		String newPassword = "NewPassword456!";

		MvcResult register = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Rania",
						  "lastName": "Reset"
						}
						""".formatted(email, oldPassword)))
				.andExpect(status().isCreated())
				.andReturn();

		String refreshCookie = register.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		mockMvc.perform(post("/api/v1/auth/forgot-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "email": "%s" }
						""".formatted(email)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").isNotEmpty());

		// Unknown email still returns 200 (anti-enumeration)
		mockMvc.perform(post("/api/v1/auth/forgot-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "email": "nobody@ensem.jee" }
						"""))
				.andExpect(status().isOk());

		String resetUrl = loggingMailService.getLastResetUrl();
		org.assertj.core.api.Assertions.assertThat(resetUrl).contains("token=");
		String token = resetUrl.substring(resetUrl.indexOf("token=") + "token=".length());

		mockMvc.perform(post("/api/v1/auth/reset-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "token": "%s",
						  "password": "%s"
						}
						""".formatted(token, newPassword)))
				.andExpect(status().isOk());

		// Reset password revokes all refresh sessions
		mockMvc.perform(cookieAuthPost("/api/v1/auth/refresh", refreshCookie))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s"
						}
						""".formatted(email, oldPassword)))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s"
						}
						""".formatted(email, newPassword)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty());

		mockMvc.perform(post("/api/v1/auth/reset-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "token": "%s",
						  "password": "AnotherPass789!"
						}
						""".formatted(token)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void malformedJsonReturns400Not401() throws Exception {
		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{not-valid-json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("Corps JSON invalide ou illisible"));
	}

	@Test
	void concurrentRefreshSerializesWithoutStaleLockException() throws Exception {
		String email = "concurrent.refresh@ensem.jee";
		String password = "Password123!";

		MvcResult register = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Concurrent",
						  "lastName": "Refresh"
						}
						""".formatted(email, password)))
				.andExpect(status().isCreated())
				.andReturn();

		String refreshCookie = register.getResponse().getCookie(AuthService.REFRESH_COOKIE).getValue();

		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch go = new CountDownLatch(1);
		List<Future<String>> futures = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			futures.add(pool.submit(() -> {
				ready.countDown();
				go.await(5, TimeUnit.SECONDS);
				try {
					AuthService.AuthResult result = authService.refresh(refreshCookie);
					return "OK:" + result.body().accessToken();
				}
				catch (BadCredentialsException ex) {
					return "UNAUTHORIZED";
				}
			}));
		}
		assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
		go.countDown();

		List<String> outcomes = new ArrayList<>();
		for (Future<String> f : futures) {
			outcomes.add(f.get(10, TimeUnit.SECONDS));
		}
		pool.shutdownNow();

		assertThat(outcomes.stream().filter(s -> s.startsWith("OK:")).count()).isEqualTo(1);
		assertThat(outcomes.stream().filter("UNAUTHORIZED"::equals).count()).isEqualTo(1);
	}

	@Test
	void sseAsyncDispatchIsPermittedAfterAuthentication() throws Exception {
		String email = "sse.async@ensem.jee";
		String password = "Password123!";

		MvcResult register = mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "email": "%s",
						  "password": "%s",
						  "firstName": "Sse",
						  "lastName": "Async"
						}
						""".formatted(email, password)))
				.andExpect(status().isCreated())
				.andReturn();

		String accessToken = JsonPath.read(register.getResponse().getContentAsString(), "$.accessToken");
		String userId = JsonPath.read(register.getResponse().getContentAsString(), "$.userId");

		MvcResult mvcResult = mockMvc.perform(get("/api/v1/notifications/stream")
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(request().asyncStarted())
				.andReturn();

		notificationSseHub.completeAll(java.util.UUID.fromString(userId));
		mvcResult.getAsyncResult(2000);
		mockMvc.perform(asyncDispatch(mvcResult))
				.andExpect(status().isOk());
	}
}
