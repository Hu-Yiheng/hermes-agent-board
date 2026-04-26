import { defineStore } from "pinia";
import type { AuthSessionPayload, AuthUser, Role } from "../services/auth";

const ACCESS_TOKEN_KEY = "hermes-agent-board.access-token";
const AUTH_USER_KEY = "hermes-agent-board.auth-user";

type AuthState = {
  accessToken: string;
  user: AuthUser | null;
  initialized: boolean;
};

const loadUser = (): AuthUser | null => {
  const raw = sessionStorage.getItem(AUTH_USER_KEY);
  if (!raw) {
    return null;
  }

  try {
    return JSON.parse(raw) as AuthUser;
  } catch {
    return null;
  }
};

export const useAuthStore = defineStore("auth", {
  state: (): AuthState => ({
    accessToken: "",
    user: null,
    initialized: false
  }),
  getters: {
    isAuthenticated: (state) => Boolean(state.accessToken),
    role: (state): Role | "" => state.user?.role ?? "",
    username: (state) => state.user?.username ?? "",
    canViewNodes: (state) => state.user?.role === "ADMIN" || state.user?.role === "OPERATOR",
    canViewReview: (state) => state.user?.role === "ADMIN" || state.user?.role === "REVIEWER",
    canViewMemory: (state) => state.user?.role === "ADMIN" || state.user?.role === "REVIEWER",
    canViewSettings: (state) => state.user?.role === "ADMIN",
    canEditBoard: (state) => state.user?.role === "ADMIN" || state.user?.role === "REVIEWER"
  },
  actions: {
    hydrate() {
      this.accessToken = sessionStorage.getItem(ACCESS_TOKEN_KEY) ?? "";
      this.user = loadUser();
      this.initialized = true;
    },
    setSession(session: AuthSessionPayload) {
      this.accessToken = session.accessToken;
      this.user = session.user;
      this.initialized = true;
      sessionStorage.setItem(ACCESS_TOKEN_KEY, session.accessToken);
      sessionStorage.setItem(AUTH_USER_KEY, JSON.stringify(session.user));
    },
    clearSession() {
      this.accessToken = "";
      this.user = null;
      this.initialized = true;
      sessionStorage.removeItem(ACCESS_TOKEN_KEY);
      sessionStorage.removeItem(AUTH_USER_KEY);
    },
    updateUser(user: AuthUser) {
      this.user = user;
      sessionStorage.setItem(AUTH_USER_KEY, JSON.stringify(user));
    }
  }
});
