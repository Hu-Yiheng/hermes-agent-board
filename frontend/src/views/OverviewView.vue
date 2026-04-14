<template>
  <section class="page-card">
    <h2>Overview</h2>
    <p>Connected to the backend summary stub so we can evolve this page incrementally.</p>

    <el-row :gutter="16">
      <el-col v-for="card in cards" :key="card.label" :span="6">
        <el-card shadow="hover">
          <div class="metric-label">{{ card.label }}</div>
          <div class="metric-value">{{ card.value }}</div>
        </el-card>
      </el-col>
    </el-row>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { fetchOverview, type OverviewPayload } from "../services/overview";

const summary = ref<OverviewPayload>({
  runningRuns: 0,
  blockedRuns: 0,
  pendingReviews: 0,
  successRate7d: 0,
  cost7dUsd: 0
});

const cards = computed(() => [
  { label: "Running Runs", value: summary.value.runningRuns },
  { label: "Blocked Runs", value: summary.value.blockedRuns },
  { label: "Pending Reviews", value: summary.value.pendingReviews },
  { label: "7d Success Rate", value: `${summary.value.successRate7d}%` }
]);

onMounted(async () => {
  summary.value = await fetchOverview();
});
</script>
