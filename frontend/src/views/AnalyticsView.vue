<template>
  <section class="page-card analytics-page">
    <header class="analytics-header">
      <div>
        <h2>Analytics</h2>
        <p>Compare profiles, see daily efficiency, and find where the spend is going.</p>
      </div>
      <div class="analytics-controls">
        <el-select v-model="filters.profileId" clearable placeholder="All profiles" style="width: 220px" @change="load">
          <el-option v-for="profile in profiles" :key="profile.id" :label="`${profile.nodeName} · ${profile.displayName}`" :value="profile.id" />
        </el-select>
        <el-select v-model="filters.days" style="width: 140px" @change="load">
          <el-option label="Last 7d" :value="7" />
          <el-option label="Last 30d" :value="30" />
          <el-option label="Last 90d" :value="90" />
        </el-select>
        <el-button type="primary" @click="load">Refresh</el-button>
      </div>
    </header>

    <el-row :gutter="16" class="kpi-row">
      <el-col v-for="kpi in kpis" :key="kpi.label" :span="6">
        <el-card shadow="hover" :body-style="{ padding: '18px' }">
          <div class="metric-label">{{ kpi.label }}</div>
          <div class="metric-value">{{ kpi.value }}</div>
          <div class="metric-hint">{{ kpi.hint }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="analytics-row">
      <el-col :span="12">
        <el-card shadow="hover" header="Daily Volume">
          <BarTrend
            :points="payload.daily.map((point) => ({ date: point.date, value: point.runCount }))"
            suffix=" runs"
          />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover" header="Daily Success Rate (%)">
          <BarTrend
            :points="payload.daily.map((point) => ({ date: point.date, value: point.successRate }))"
            suffix="%"
          />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="analytics-row">
      <el-col :span="14">
        <el-card shadow="hover" header="Profile Comparison">
          <el-table :data="payload.profiles" empty-text="No runs in window." size="small">
            <el-table-column label="Profile" min-width="160">
              <template #default="{ row }">{{ row.profileName }}</template>
            </el-table-column>
            <el-table-column label="Runs" prop="runCount" width="100" />
            <el-table-column label="Success" width="200">
              <template #default="{ row }">
                <el-progress :percentage="Number(row.successRate || 0)" :stroke-width="10" />
              </template>
            </el-table-column>
            <el-table-column label="Takeover" width="120">
              <template #default="{ row }">{{ Number(row.humanTakeoverRate || 0).toFixed(1) }}%</template>
            </el-table-column>
            <el-table-column label="Cost (USD)" width="120">
              <template #default="{ row }">${{ Number(row.costUsd || 0).toFixed(2) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="hover" header="Failure Categories">
          <ul v-if="payload.errorCategories.length" class="overview-list">
            <li v-for="category in payload.errorCategories" :key="category.category">
              <div class="overview-list-row">
                <strong>{{ category.category }}</strong>
                <span>{{ category.count }}</span>
              </div>
            </li>
          </ul>
          <el-empty v-else description="No failures detected." :image-size="80" />
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="hover" header="Daily Detail" style="margin-top: 16px">
      <el-table :data="payload.daily" empty-text="No daily metrics." size="small">
        <el-table-column prop="date" label="Date" width="160" />
        <el-table-column prop="runCount" label="Runs" width="120" />
        <el-table-column label="Success Rate" width="200">
          <template #default="{ row }">
            <el-progress :percentage="Number(row.successRate || 0)" :stroke-width="10" />
          </template>
        </el-table-column>
        <el-table-column label="Cost (USD)" width="180">
          <template #default="{ row }">${{ Number(row.costUsd || 0).toFixed(2) }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { fetchAnalytics, type AnalyticsPayload } from "../services/analytics";
import { fetchNodes, type NodeItem, type NodeProfile } from "../services/nodes";
import BarTrend from "../components/BarTrend.vue";

const filters = reactive({ profileId: undefined as number | undefined, days: 30 });

const empty: AnalyticsPayload = {
  summary: {
    runCount: 0,
    succeededRuns: 0,
    failedRuns: 0,
    successRate: 0,
    humanTakeoverRate: 0,
    totalCostUsd: 0,
    costPerSuccessUsd: null
  },
  daily: [],
  profiles: [],
  errorCategories: [],
  generatedAt: ""
};

type FlatProfile = NodeProfile & { nodeName: string };

const payload = ref<AnalyticsPayload>(empty);
const profiles = ref<FlatProfile[]>([]);

const load = async () => {
  payload.value = await fetchAnalytics({ profileId: filters.profileId, days: filters.days });
};

const loadProfiles = async () => {
  const nodes: NodeItem[] = await fetchNodes();
  const flat: FlatProfile[] = [];
  for (const node of nodes) {
    for (const profile of node.profiles ?? []) {
      flat.push({ ...profile, nodeName: node.name });
    }
  }
  profiles.value = flat;
};

const kpis = computed(() => {
  const summary = payload.value.summary;
  return [
    { label: "Runs", value: summary.runCount, hint: `${summary.succeededRuns} succeeded · ${summary.failedRuns} failed` },
    { label: "Success Rate", value: `${Number(summary.successRate || 0).toFixed(1)}%`, hint: "Across selected window" },
    { label: "Takeover", value: `${Number(summary.humanTakeoverRate || 0).toFixed(1)}%`, hint: "Manual intervention rate" },
    {
      label: "Total Cost",
      value: `$${Number(summary.totalCostUsd || 0).toFixed(2)}`,
      hint: summary.costPerSuccessUsd == null ? "No successes" : `$${Number(summary.costPerSuccessUsd).toFixed(4)} per success`
    }
  ];
});

onMounted(async () => {
  await loadProfiles();
  await load();
});
</script>

<style scoped>
.analytics-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.analytics-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.analytics-controls {
  display: flex;
  gap: 12px;
}

.kpi-row :deep(.el-col),
.analytics-row :deep(.el-col) {
  margin-bottom: 16px;
}

.metric-hint {
  color: #6b7c8d;
  font-size: 12px;
  margin-top: 6px;
}

.overview-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.overview-list-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
}
</style>
