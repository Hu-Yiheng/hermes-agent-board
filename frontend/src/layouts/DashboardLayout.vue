<template>
  <div class="dashboard-shell">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-mark">HA</span>
        <div>
          <strong>Hermes Agent</strong>
          <p>Board</p>
        </div>
      </div>
      <nav class="nav-links">
        <RouterLink
          v-for="item in visibleNavItems"
          :key="item.path"
          :to="item.path"
          class="nav-link"
          active-class="nav-link-active"
        >
          {{ item.label }}
        </RouterLink>
      </nav>
    </aside>
    <main class="content">
      <header class="topbar">
        <div>
          <h1>Hermes Agent Board</h1>
          <p>Multi-node Hermes operations and review workspace</p>
        </div>
        <div class="topbar-actions">
          <el-tag type="success" effect="dark">{{ authStore.role || "Guest" }}</el-tag>
          <el-button text type="primary" @click="handleLogout">Sign Out</el-button>
        </div>
      </header>
      <section class="page-body">
        <RouterView />
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";
import { useRouter } from "vue-router";
import { useAuthStore } from "../stores/auth";
import { logout } from "../services/auth";

const router = useRouter();
const authStore = useAuthStore();

const navItems = [
  { path: "/overview", label: "Overview", visible: () => true },
  { path: "/board", label: "Board", visible: () => true },
  { path: "/runs", label: "Runs", visible: () => true },
  { path: "/review", label: "Review", visible: () => authStore.canViewReview },
  { path: "/memory", label: "Memory", visible: () => authStore.canViewMemory },
  { path: "/skills", label: "Skills", visible: () => true },
  { path: "/automations", label: "Automations", visible: () => authStore.canViewNodes },
  { path: "/analytics", label: "Analytics", visible: () => true },
  { path: "/nodes", label: "Nodes / Profiles", visible: () => authStore.canViewNodes },
  { path: "/settings", label: "Settings", visible: () => authStore.canViewSettings }
] as const;

const visibleNavItems = computed(() => navItems.filter((item) => item.visible()));

const handleLogout = async () => {
  try {
    await logout();
  } finally {
    authStore.clearSession();
    await router.push("/login");
  }
};
</script>
