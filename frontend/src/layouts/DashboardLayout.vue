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
          v-for="item in navItems"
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
        <el-tag type="success" effect="dark">P0 Scaffold</el-tag>
      </header>
      <section class="page-body">
        <RouterView />
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
const navItems = [
  { path: "/overview", label: "Overview" },
  { path: "/board", label: "Board" },
  { path: "/runs", label: "Runs" },
  { path: "/review", label: "Review" },
  { path: "/memory", label: "Memory" },
  { path: "/analytics", label: "Analytics" },
  { path: "/nodes", label: "Nodes / Profiles" },
  { path: "/settings", label: "Settings" }
];
</script>
