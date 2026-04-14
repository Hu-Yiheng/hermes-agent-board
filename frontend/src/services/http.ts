import axios, { type InternalAxiosRequestConfig } from "axios";
import { useAuthStore } from "../stores/auth";
import pinia from "../stores/pinia";
import { refreshSession } from "./auth";

declare module "axios" {
  export interface InternalAxiosRequestConfig {
    _retry?: boolean;
  }
}

const baseURL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api";

export const http = axios.create({
  baseURL,
  timeout: 10000,
  withCredentials: true
});

let refreshPromise: Promise<string | null> | null = null;

const store = () => useAuthStore(pinia);

http.interceptors.request.use((config) => {
  const authStore = store();
  const token = authStore.accessToken;
  if (token) {
    config.headers = config.headers ?? {};
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config as InternalAxiosRequestConfig | undefined;
    const status = error.response?.status;
    const url = originalRequest?.url ?? "";
    const authStore = store();

    if (!originalRequest || status !== 401 || originalRequest._retry || url.includes("/auth/login") || url.includes("/auth/refresh")) {
      return Promise.reject(error);
    }

    originalRequest._retry = true;

    if (!refreshPromise) {
      refreshPromise = refreshSession()
        .then((session) => {
          authStore.setSession(session);
          return session.accessToken;
        })
        .catch(() => {
          authStore.clearSession();
          window.location.href = "/login";
          return null;
        })
        .finally(() => {
          refreshPromise = null;
        });
    }

    const token = await refreshPromise;
    if (!token) {
      return Promise.reject(error);
    }

    originalRequest.headers = originalRequest.headers ?? {};
    originalRequest.headers.Authorization = `Bearer ${token}`;
    return http(originalRequest);
  }
);
