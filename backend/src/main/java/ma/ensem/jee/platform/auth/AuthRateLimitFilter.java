package ma.ensem.jee.platform.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

	private static final Set<String> POST_LIMITED_PATHS = Set.of(
			"/api/v1/auth/login",
			"/api/v1/auth/register",
			"/api/v1/auth/forgot-password",
			"/api/v1/auth/refresh",
			"/api/v1/auth/reset-password",
			"/api/v1/auth/2fa/verify",
			"/api/v1/me/2fa/setup",
			"/api/v1/me/2fa/confirm");

	private static final Set<String> DELETE_LIMITED_PATHS = Set.of(
			"/api/v1/me/2fa");

	private final AuthRateLimiter rateLimiter;
	private final AuthRateLimitProperties properties;

	public AuthRateLimitFilter(AuthRateLimiter rateLimiter, AuthRateLimitProperties properties) {
		this.rateLimiter = rateLimiter;
		this.properties = properties;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		if (!properties.isEnabled()) {
			return true;
		}
		String method = request.getMethod();
		String path = normalizePath(request);
		if (HttpMethod.POST.matches(method)) {
			return !POST_LIMITED_PATHS.contains(path);
		}
		if (HttpMethod.DELETE.matches(method)) {
			return !DELETE_LIMITED_PATHS.contains(path);
		}
		return true;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String path = normalizePath(request);
		String client = clientKey(request, properties.isTrustForwardedHeaders());
		String key = request.getMethod() + "|" + path + "|" + client;

		if (!rateLimiter.tryAcquire(
				key,
				properties.getMaxRequests(),
				properties.getWindowSeconds(),
				properties.getMaxKeys())) {
			response.setStatus(429);
			response.setHeader("Retry-After", String.valueOf(properties.getWindowSeconds()));
			response.setCharacterEncoding(StandardCharsets.UTF_8.name());
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.getWriter().write(
					"{\"error\":\"Trop de tentatives. Réessaie dans quelques instants.\"}");
			return;
		}

		filterChain.doFilter(request, response);
	}

	static String normalizePath(HttpServletRequest request) {
		String uri = request.getRequestURI();
		if (uri == null || uri.isBlank()) {
			return "/";
		}
		String contextPath = request.getContextPath();
		if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
			uri = uri.substring(contextPath.length());
		}

		String[] rawSegments = uri.split("/");
		List<String> normalized = new ArrayList<>(rawSegments.length);
		for (String raw : rawSegments) {
			int semi = raw.indexOf(';');
			String seg = semi >= 0 ? raw.substring(0, semi) : raw;
			if (seg.isEmpty() || ".".equals(seg)) {
				continue;
			}
			if ("..".equals(seg)) {
				if (!normalized.isEmpty()) {
					normalized.remove(normalized.size() - 1);
				}
				continue;
			}
			normalized.add(seg);
		}
		return normalized.isEmpty() ? "/" : "/" + String.join("/", normalized);
	}

	static String clientKey(HttpServletRequest request, boolean trustForwardedHeaders) {
		if (trustForwardedHeaders) {
			String forwarded = request.getHeader("X-Forwarded-For");
			if (forwarded != null && !forwarded.isBlank()) {
				String[] parts = forwarded.split(",");
				for (int i = parts.length - 1; i >= 0; i--) {
					String candidate = parts[i].trim();
					if (!candidate.isEmpty()) {
						return candidate;
					}
				}
			}
		}
		String remote = request.getRemoteAddr();
		return remote != null ? remote : "unknown";
	}
}
