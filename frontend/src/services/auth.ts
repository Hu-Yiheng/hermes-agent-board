import { http } from "./http";

export type Role = "ADMIN" | "OPERATOR" | "REVIEWER";

export type AuthUser = {
  username: string;
  role: Role;
};

export type AuthSessionPayload = {
  accessToken: string;
  expiresAt: string;
  user: AuthUser;
};

export type LoginPayload = {
  username: string;
  password: string;
};

export const login = async (payload: LoginPayload) => {
  const { data } = await http.post<AuthSessionPayload>("/auth/login", payload);
  return data;
};

export const refreshSession = async () => {
  const { data } = await http.post<AuthSessionPayload>("/auth/refresh");
  return data;
};

export const logout = async () => {
  await http.post("/auth/logout");
};

export const fetchCurrentUser = async () => {
  const { data } = await http.get<AuthUser>("/auth/me");
  return data;
};
