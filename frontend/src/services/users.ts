import { http } from "./http";
import type { Role } from "./auth";

export type UserAccount = {
  id: number;
  username: string;
  role: Role;
};

export const fetchUsers = async () => {
  const { data } = await http.get<UserAccount[]>("/users");
  return data;
};

export const updateUserRole = async (userId: number, role: Role) => {
  const { data } = await http.patch<UserAccount>(`/users/${userId}/role`, { role });
  return data;
};
