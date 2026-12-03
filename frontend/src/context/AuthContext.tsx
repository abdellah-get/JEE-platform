"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { usePathname, useRouter } from "next/navigation";

import * as api from "@/lib/api";
import { safeNextPath } from "@/lib/safe-redirect";
import {
  clearSession,
  getStoredUser,
  saveSession,
  scrubLegacyAccessTokenStorage,
} from "@/lib/auth-storage";
import type { AuthResponse, AuthUser } from "@/lib/types";

type AuthContextValue = {
  user: AuthUser | null;
  accessToken: string | null;
  loading: boolean;
  login: (
    email: string,
    password: string,
  ) => Promise<{ requiresTwoFactor: boolean; preAuthToken?: string }>;
  verifyTwoFactor: (preAuthToken: string, code: string) => Promise<void>;
  register: (input: {
    email: string;
    password: string;
    firstName: string;
    lastName: string;
  }) => Promise<{ pendingApproval: boolean; message: string }>;
  logout: () => Promise<void>;
  /** Re-run cookie refresh after a transient API failure (no logout). */
  resumeSession: () => Promise<boolean>;
  refreshProfile: () => Promise<void>;
  updateLocalUser: (user: AuthUser) => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

const AUTH_ROUTE_PREFIXES = [
  "/login",
  "/register",
  "/forgot-password",
  "/reset-password",
] as const;

const APP_PREFIXES = [
  "/dashboard",
  "/projects",
  "/tasks",
  "/announcements",
  "/events",
  "/calendar",
  "/notifications",
  "/profile",
  "/admin",
] as const;

function isAuthRoute(path: string) {
  return AUTH_ROUTE_PREFIXES.some(
    (p) => path === p || path.startsWith(`${p}/`),
  );
}

function isAppPath(path: string) {
  const bare = path.split("?")[0] ?? path;
  return APP_PREFIXES.some((p) => bare === p || bare.startsWith(`${p}/`));
}

function toUser(res: AuthResponse): AuthUser {
  return {
    userId: res.userId,
    email: res.email,
    firstName: res.firstName ?? "",
    lastName: res.lastName ?? "",
    clubRole: res.clubRole ?? "MEMBRE",
  };
}

/** Hard navigation after clearing cookies — avoids soft-nav races with middleware. */
function goToLogin(nextPath: string) {
  const safe = safeNextPath(nextPath);
  const next = !isAuthRoute(safe) ? safe : "/dashboard";
  const dest = `/login?next=${encodeURIComponent(next)}`;
  if (typeof window !== "undefined") {
    window.location.replace(dest);
  }
}

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const router = useRouter();
  const pathname = usePathname();
  const returnToRef = useRef("/dashboard");

  // Remember last app page for post-logout ?next= (pathname can lag during soft nav).
  useEffect(() => {
    if (pathname && !isAuthRoute(pathname)) {
      const search =
        typeof window !== "undefined" ? window.location.search : "";
      returnToRef.current = `${pathname}${search}`;
    }
  }, [pathname]);

  const applyAuth = useCallback((res: AuthResponse) => {
    if (!res.accessToken) {
      throw new Error("Jeton d’accès manquant");
    }
    const nextUser = toUser(res);
    saveSession(res.accessToken, nextUser);
    setAccessToken(res.accessToken);
    setUser(nextUser);
  }, []);

  useEffect(() => {
    api.setAuthSessionHandlers({
      onRefreshed: applyAuth,
      onCleared: () => {
        setAccessToken(null);
        setUser(null);
        goToLogin(returnToRef.current);
      },
    });
    return () => api.setAuthSessionHandlers({});
  }, [applyAuth]);

  useEffect(() => {
    let cancelled = false;
    scrubLegacyAccessTokenStorage();
    // Optimistic UI from cached profile; access JWT always rehydrated via HttpOnly refresh.
    const stored = getStoredUser();
    if (stored) {
      setUser(stored);
    }

    const hydrate = async (attempt = 0): Promise<void> => {
      try {
        const res = await api.refresh();
        if (!cancelled) applyAuth(res);
      } catch (err) {
        if (cancelled) return;
        const expired =
          err instanceof api.ApiError && err.status === 401;
        if (expired) {
          clearSession();
          setAccessToken(null);
          setUser(null);
          if (pathname && isAppPath(pathname)) {
            goToLogin(`${pathname}${window.location.search}`);
          }
          return;
        }
        // Cold start / 403 CSRF / 429 / network: retry (never treat as logout).
        if (attempt < 2) {
          await new Promise((r) => setTimeout(r, 1500 * (attempt + 1)));
          if (!cancelled) await hydrate(attempt + 1);
        }
      }
    };

    void hydrate().finally(() => {
      if (!cancelled) setLoading(false);
    });

    return () => {
      cancelled = true;
    };
    // Boot once on mount — do not re-run on router/pathname (refresh rotation races).
    // eslint-disable-next-line react-hooks/exhaustive-deps -- intentional mount-only hydrate
  }, [applyAuth]);

  const login = useCallback(
    async (email: string, password: string) => {
      const res = await api.login({ email, password });
      if (res.requiresTwoFactor && res.preAuthToken) {
        return {
          requiresTwoFactor: true as const,
          preAuthToken: res.preAuthToken,
        };
      }
      applyAuth(res);
      return { requiresTwoFactor: false as const };
    },
    [applyAuth],
  );

  const verifyTwoFactor = useCallback(
    async (preAuthToken: string, code: string) => {
      const res = await api.verifyTwoFactor({ preAuthToken, code });
      applyAuth(res);
    },
    [applyAuth],
  );

  const register = useCallback(
    async (input: {
      email: string;
      password: string;
      firstName: string;
      lastName: string;
    }) => {
      const res = await api.register(input);
      if (res.pendingApproval || !res.accessToken) {
        return {
          pendingApproval: true,
          message:
            res.message ||
            "Compte créé. En attente d'activation par le bureau.",
        };
      }
      applyAuth({
        accessToken: res.accessToken,
        tokenType: res.tokenType ?? "Bearer",
        expiresInMinutes: res.expiresInMinutes,
        userId: res.userId!,
        email: res.email!,
        firstName: res.firstName!,
        lastName: res.lastName!,
        clubRole: res.clubRole!,
      });
      router.replace("/dashboard");
      return { pendingApproval: false, message: res.message };
    },
    [applyAuth, router],
  );

  const logout = useCallback(async () => {
    try {
      await api.logout();
    } catch {
      // ignore network errors on logout
    }
    clearSession();
    setAccessToken(null);
    setUser(null);
    window.location.replace("/login");
  }, []);

  const updateLocalUser = useCallback(
    (next: AuthUser) => {
      if (!accessToken) return;
      saveSession(accessToken, next);
      setUser(next);
    },
    [accessToken],
  );

  const resumeSession = useCallback(async () => {
    try {
      const res = await api.refresh();
      applyAuth(res);
      return true;
    } catch (err) {
      if (err instanceof api.ApiError && err.status === 401) {
        clearSession();
        setAccessToken(null);
        setUser(null);
        goToLogin(returnToRef.current);
      }
      return false;
    }
  }, [applyAuth]);

  const refreshProfile = useCallback(async () => {
    if (!accessToken) return;
    const me = await api.getMe(accessToken);
    updateLocalUser(api.meToAuthUser(me));
  }, [accessToken, updateLocalUser]);

  const value = useMemo(
    () => ({
      user,
      accessToken,
      loading,
      login,
      verifyTwoFactor,
      register,
      logout,
      resumeSession,
      refreshProfile,
      updateLocalUser,
    }),
    [
      user,
      accessToken,
      loading,
      login,
      verifyTwoFactor,
      register,
      logout,
      resumeSession,
      refreshProfile,
      updateLocalUser,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used within AuthProvider");
  }
  return ctx;
}
