package ma.ensem.jee.platform.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@TestPropertySource(properties = {
		"app.auth.rate-limit.enabled=true",
		"app.auth.rate-limit.max-requests=3",
		"app.auth.rate-limit.window-seconds=60"
})
class AuthRateLimitFilterTest {

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private AuthRateLimiter rateLimiter;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		rateLimiter.reset();
		this.mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(
				org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
	}

	@Test
	void loginReturns429AfterExceedingLimit() throws Exception {
		String body = """
				{ "email": "nobody@ensem.jee", "password": "wrong-password" }
				""";

		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/v1/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(body)
					.with(request -> {
						request.setRemoteAddr("203.0.113.10");
						return request;
					}))
					.andExpect(status().isUnauthorized());
		}

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.10");
					return request;
				}))
				.andExpect(status().isTooManyRequests())
				.andExpect(header().string("Retry-After", "60"))
				.andExpect(jsonPath("$.error").value("Trop de tentatives. Réessaie dans quelques instants."));
	}

	@Test
	void differentIpsAreTrackedSeparately() throws Exception {
		String body = """
				{ "email": "nobody@ensem.jee", "password": "wrong-password" }
				""";

		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/v1/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(body)
					.with(request -> {
						request.setRemoteAddr("203.0.113.20");
						return request;
					}))
					.andExpect(status().isUnauthorized());
		}

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.21");
					return request;
				}))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void refreshReturns429AfterExceedingLimit() throws Exception {
		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/v1/auth/refresh")
					.header(AuthCookieCsrfFilter.CSRF_HEADER, AuthCookieCsrfFilter.CSRF_HEADER_VALUE)
					.with(request -> {
						request.setRemoteAddr("203.0.113.30");
						return request;
					}))
					.andExpect(status().isUnauthorized());
		}

		mockMvc.perform(post("/api/v1/auth/refresh")
				.header(AuthCookieCsrfFilter.CSRF_HEADER, AuthCookieCsrfFilter.CSRF_HEADER_VALUE)
				.with(request -> {
					request.setRemoteAddr("203.0.113.30");
					return request;
				}))
				.andExpect(status().isTooManyRequests())
				.andExpect(header().string("Retry-After", "60"));
	}

	@Test
	void resetPasswordReturns429AfterExceedingLimit() throws Exception {
		String body = """
				{ "token": "not-a-real-token", "password": "NewPassword456!" }
				""";

		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/v1/auth/reset-password")
					.contentType(MediaType.APPLICATION_JSON)
					.content(body)
					.with(request -> {
						request.setRemoteAddr("203.0.113.40");
						return request;
					}))
					.andExpect(status().isUnauthorized());
		}

		mockMvc.perform(post("/api/v1/auth/reset-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.40");
					return request;
				}))
				.andExpect(status().isTooManyRequests())
				.andExpect(header().string("Retry-After", "60"));
	}

	@Test
	void twoFactorVerifyReturns429AfterExceedingLimit() throws Exception {
		String body = """
				{ "preAuthToken": "invalid", "code": "000000" }
				""";

		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/v1/auth/2fa/verify")
					.contentType(MediaType.APPLICATION_JSON)
					.content(body)
					.with(request -> {
						request.setRemoteAddr("203.0.113.50");
						return request;
					}))
					.andExpect(status().isUnauthorized());
		}

		mockMvc.perform(post("/api/v1/auth/2fa/verify")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.50");
					return request;
				}))
				.andExpect(status().isTooManyRequests())
				.andExpect(header().string("Retry-After", "60"));
	}

	@Test
	void meTwoFactorConfirmAndDisableAreRateLimited() throws Exception {
		String body = """
				{ "code": "000000" }
				""";

		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/v1/me/2fa/confirm")
					.contentType(MediaType.APPLICATION_JSON)
					.content(body)
					.with(request -> {
						request.setRemoteAddr("203.0.113.55");
						return request;
					}))
					.andExpect(status().isUnauthorized());

			mockMvc.perform(delete("/api/v1/me/2fa")
					.contentType(MediaType.APPLICATION_JSON)
					.content(body)
					.with(request -> {
						request.setRemoteAddr("203.0.113.55");
						return request;
					}))
					.andExpect(status().isUnauthorized());
		}

		mockMvc.perform(post("/api/v1/me/2fa/confirm")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.55");
					return request;
				}))
				.andExpect(status().isTooManyRequests());

		mockMvc.perform(delete("/api/v1/me/2fa")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.55");
					return request;
				}))
				.andExpect(status().isTooManyRequests());
	}

	@Test
	void spoofedXForwardedForDoesNotBypassWhenUntrusted() throws Exception {
		String body = """
				{ "email": "nobody@ensem.jee", "password": "wrong-password" }
				""";

		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/v1/auth/login")
					.header("X-Forwarded-For", "198.51.100." + i)
					.contentType(MediaType.APPLICATION_JSON)
					.content(body)
					.with(request -> {
						request.setRemoteAddr("203.0.113.60");
						return request;
					}))
					.andExpect(status().isUnauthorized());
		}

		mockMvc.perform(post("/api/v1/auth/login")
				.header("X-Forwarded-For", "198.51.100.99")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.60");
					return request;
				}))
				.andExpect(status().isTooManyRequests());
	}

	@Test
	void trailingSlashAndNormalizedPathsShareSameBucket() throws Exception {
		String body = """
				{ "email": "nobody@ensem.jee", "password": "wrong-password" }
				""";

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.70");
					return request;
				}))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login/")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.70");
					return request;
				}))
				.andExpect(status().isNotFound());

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.70");
					return request;
				}))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body)
				.with(request -> {
					request.setRemoteAddr("203.0.113.70");
					return request;
				}))
				.andExpect(status().isTooManyRequests());

		MockHttpServletRequest normReq = new MockHttpServletRequest("POST", "/api/v1/auth//foo/../2fa/verify;jsessionid=abc");
		assertThat(AuthRateLimitFilter.normalizePath(normReq)).isEqualTo("/api/v1/auth/2fa/verify");
	}

	@Test
	void trustedProxyClientKeyUsesRightmostHop() {
		MockHttpServletRequest req = new MockHttpServletRequest();
		req.setRemoteAddr("10.0.0.1");
		req.addHeader("X-Forwarded-For", "198.51.100.99, 203.0.113.88");

		assertThat(AuthRateLimitFilter.clientKey(req, false)).isEqualTo("10.0.0.1");
		assertThat(AuthRateLimitFilter.clientKey(req, true)).isEqualTo("203.0.113.88");
	}
}
