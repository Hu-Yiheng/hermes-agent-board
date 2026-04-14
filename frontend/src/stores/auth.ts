import { defineStore } from "pinia";

type AuthState = {
  token: string;
  username: string;
  role: string;
};

export const useAuthStore = defineStore("auth", {
  state: (): AuthState => ({
    token: "",
    username: "",
    role: ""
  }),
  actions: {
    setSession(token: string, username: string, role: string) {
      this.token = token;
      this.username = username;
      this.role = role;
    },
    clearSession() {
      this.token = "";
      this.username = "";
      this.role = "";
    }
  }
});
