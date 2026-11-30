package ma.ensem.jee.platform.auth;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Simple in-memory sliding-window limiter (per key) with bounded capacity.
 * Suitable for a single-instance club deploy (Render free).
 */
@Component
public class AuthRateLimiter {

	static final int DEFAULT_MAX_KEYS = 10_000;

	private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

	/**
	 * @return true if the request is allowed
	 */
	public boolean tryAcquire(String key, int maxRequests, int windowSeconds) {
		return tryAcquire(key, maxRequests, windowSeconds, DEFAULT_MAX_KEYS);
	}

	public boolean tryAcquire(String key, int maxRequests, int windowSeconds, int maxKeys) {
		long now = System.currentTimeMillis();
		long windowStart = now - (windowSeconds * 1000L);
		int cap = Math.max(1, maxKeys);

		if (hits.size() >= cap && !hits.containsKey(key)) {
			evictExpiredOrExcess(windowStart, cap);
		}

		boolean[] allowed = new boolean[1];
		hits.compute(key, (k, existing) -> {
			Deque<Long> timestamps = existing != null ? existing : new ArrayDeque<>();
			while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
				timestamps.pollFirst();
			}
			if (timestamps.size() >= maxRequests) {
				allowed[0] = false;
				return timestamps;
			}
			timestamps.addLast(now);
			allowed[0] = true;
			return timestamps;
		});
		return allowed[0];
	}

	private void evictExpiredOrExcess(long windowStart, int cap) {
		hits.entrySet().removeIf(entry -> {
			Deque<Long> q = entry.getValue();
			synchronized (q) {
				while (!q.isEmpty() && q.peekFirst() < windowStart) {
					q.pollFirst();
				}
				return q.isEmpty();
			}
		});

		if (hits.size() >= cap) {
			int toRemove = Math.max(1, cap / 10);
			Iterator<String> it = hits.keySet().iterator();
			while (it.hasNext() && toRemove > 0 && hits.size() >= cap) {
				hits.remove(it.next());
				toRemove--;
			}
		}
	}

	int size() {
		return hits.size();
	}

	/** Test helper — clears all counters. */
	void reset() {
		hits.clear();
	}
}
