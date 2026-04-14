<template>
  <div class="login-shell">
    <div class="login-card">
      <h1>Sign In</h1>
      <p>Use the seeded accounts to access the real JWT + refresh-cookie auth flow.</p>
      <el-alert
        title="Seeded users: admin/admin123, operator/operator123, reviewer/reviewer123"
        type="info"
        :closable="false"
        style="margin-bottom: 16px"
      />
      <el-alert v-if="errorMessage" :title="errorMessage" type="error" :closable="false" style="margin-bottom: 16px" />
      <el-form label-position="top" @submit.prevent="submitLogin">
        <el-form-item label="Username">
          <el-input v-model="form.username" placeholder="admin" />
        </el-form-item>
        <el-form-item label="Password">
          <el-input v-model="form.password" type="password" placeholder="admin123" show-password @keyup.enter="submitLogin" />
        </el-form-item>
        <el-button type="primary" size="large" :loading="submitting" @click="submitLogin">Continue</el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { login } from "../services/auth";
import { useAuthStore } from "../stores/auth";

const router = useRouter();
const route = useRoute();
const authStore = useAuthStore();

const form = reactive({
  username: "admin",
  password: "admin123"
});
const submitting = ref(false);
const errorMessage = ref("");

const fallbackRoute = {
  ADMIN: "/overview",
  OPERATOR: "/nodes",
  REVIEWER: "/review"
} as const;

const submitLogin = async () => {
  submitting.value = true;
  errorMessage.value = "";

  try {
    const session = await login(form);
    authStore.setSession(session);
    const redirect = typeof route.query.redirect === "string" ? route.query.redirect : fallbackRoute[session.user.role];
    await router.push(redirect);
  } catch {
    errorMessage.value = "Invalid username or password.";
  } finally {
    submitting.value = false;
  }
};
</script>
