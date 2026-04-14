<template>
  <section class="page-card">
    <h2>Analytics</h2>
    <p>Analytics page is backed by the API contract we defined for the control plane.</p>

    <el-row :gutter="16">
      <el-col :span="8">
        <el-card shadow="hover">
          <div class="metric-label">Cost Trend Points</div>
          <div class="metric-value">{{ payload.costTrend.length }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="hover">
          <div class="metric-label">Success Trend Points</div>
          <div class="metric-value">{{ payload.successTrend.length }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="hover">
          <div class="metric-label">Top Profiles</div>
          <div class="metric-value">{{ payload.topProfiles.length }}</div>
        </el-card>
      </el-col>
    </el-row>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { fetchAnalytics, type AnalyticsPayload } from "../services/analytics";

const payload = ref<AnalyticsPayload>({
  costTrend: [],
  successTrend: [],
  topProfiles: []
});

onMounted(async () => {
  payload.value = await fetchAnalytics();
});
</script>
