<template>
  <section class="page-card overview-page">
    <header class="overview-header">
      <div>
        <h2>Overview</h2>
        <p>System health, queues, sustainability, and what needs your attention right now.</p>
      </div>
      <div class="overview-controls">
        <el-select
          v-model="filters.profileId"
          clearable
          placeholder="All profiles"
          style="width: 200px"
          @change="loadOverview"
        >
          <el-option v-for="profile in profiles" :key="profile.id" :label="profileLabel(profile)" :value="profile.id" />
        </el-select>
        <el-select v-model="filters.days" style="width: 140px" @change="loadOverview">
          <el-option label="Last 24h" :value="1" />
          <el-option label="Last 7d" :value="7" />
          <el-option label="Last 30d" :value="30" />
        </el-select>
        <el-button type="primary" @click="loadOverview">Refresh</el-button>
      </div>
    </header>

    <el-row :gutter="16" class="metric-row">
      <el-col v-for="card in metricCards" :key="card.label" :span="6">
        <el-card shadow="hover" :body-style="{ padding: '18px' }">
          <div class="metric-label">{{ card.label }}</div>
          <div class="metric-value">{{ card.value }}</div>
          <div v-if="card.hint" class="metric-hint">{{ card.hint }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row v-if="hasBudgetLimits" :gutter="16" class="overview-row">
      <el-col :span="24">
        <el-card shadow="hover" header="Budget">
          <div class="budget-grid">
            <div v-for="bucket in budgetBuckets" :key="bucket.label" class="budget-bucket">
              <div class="budget-bucket-head">
                <span>{{ bucket.label }}</span>
                <strong>${{ bucket.spend.toFixed(2) }} <small v-if="bucket.limit != null">/ ${{ bucket.limit.toFixed(2) }}</small></strong>
              </div>
              <el-progress
                v-if="bucket.limit != null"
                :percentage="Math.min(100, Math.round(bucket.utilization ?? 0))"
                :status="budgetProgressStatus(bucket.utilization)"
                :stroke-width="14"
              />
              <span v-else class="budget-meta">No limit set</span>
            </div>
          </div>
          <el-alert
            v-if="budgetSeverity !== 'ok'"
            style="margin-top: 12px"
            :title="budgetAlertText"
            :type="budgetAlertType"
            show-icon
            :closable="false"
          />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="overview-row">
      <el-col :span="14">
        <el-card shadow="hover" header="Profile Health">
          <el-table :data="payload.profileHealth" empty-text="No profile activity in this window." size="small">
            <el-table-column prop="profileName" label="Profile" min-width="160">
              <template #default="{ row }">
                <strong>{{ row.profileName }}</strong>
                <p style="margin: 0; color: #6b7c8d; font-size: 12px">{{ row.nodeName || "-" }}</p>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="State" width="110">
              <template #default="{ row }">
                <el-tag :type="row.status === 'READY' ? 'success' : 'info'">{{ row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="Runs" prop="runCount" width="80" />
            <el-table-column label="Success" width="160">
              <template #default="{ row }">
                <el-progress :percentage="Number(row.successRate || 0)" :stroke-width="10" :status="successProgressStatus(row.successRate)" />
              </template>
            </el-table-column>
            <el-table-column label="Blocked" prop="blockedRuns" width="90" />
            <el-table-column label="Cost (USD)" width="120">
              <template #default="{ row }">${{ Number(row.costUsd || 0).toFixed(2) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="hover" header="Recent Incidents">
          <ul v-if="payload.recentIncidents.length" class="overview-list">
            <li v-for="incident in payload.recentIncidents" :key="incident.runId">
              <div class="overview-list-row">
                <RouterLink :to="`/runs/${incident.runId}`" class="overview-list-title">{{ incident.title }}</RouterLink>
                <el-tag :type="incident.status === 'FAILED' ? 'danger' : 'warning'" size="small">{{ incident.status }}</el-tag>
              </div>
              <p class="overview-list-meta">
                {{ incident.profileName || "-" }} · {{ incident.rootCauseCategory || "uncategorised" }}
              </p>
              <p v-if="incident.blockerReason" class="overview-list-meta">{{ incident.blockerReason }}</p>
            </li>
          </ul>
          <el-empty v-else description="No recent incidents." :image-size="80" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="overview-row">
      <el-col :span="12">
        <el-card shadow="hover" header="Cost Trend">
          <Chart :option="trendLineOption(payload.costTrend, { yLabel: 'USD', valueFormatter: (v: number) => `$${v.toFixed(2)}` })" :height="200" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover" header="Success Trend (%)">
          <Chart :option="successTrendOption(payload.successTrend)" :height="200" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="overview-row">
      <el-col :span="12">
        <el-card shadow="hover" header="Promote Candidates">
          <ul v-if="payload.promoteCandidates.length" class="overview-list">
            <li v-for="candidate in payload.promoteCandidates" :key="candidate.runId">
              <div class="overview-list-row">
                <RouterLink :to="`/runs/${candidate.runId}`" class="overview-list-title">{{ candidate.title }}</RouterLink>
                <span>${{ Number(candidate.estimatedCostUsd || 0).toFixed(2) }}</span>
              </div>
              <p class="overview-list-meta">
                {{ candidate.profileName || "-" }} · {{ candidate.toolCallCount ?? 0 }} tool calls
              </p>
            </li>
          </ul>
          <el-empty v-else description="No successful runs ready to promote yet." :image-size="80" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover" header="Live Run Ticker">
          <ul v-if="payload.liveTicker.length" class="overview-list">
            <li v-for="ticker in payload.liveTicker" :key="ticker.runId">
              <div class="overview-list-row">
                <RouterLink :to="`/runs/${ticker.runId}`" class="overview-list-title">{{ ticker.title }}</RouterLink>
                <span>{{ ticker.model || "-" }}</span>
              </div>
              <p class="overview-list-meta">{{ ticker.profileName || "-" }} · started {{ formatTime(ticker.startedAt) }}</p>
            </li>
          </ul>
          <el-empty v-else description="No live runs at the moment." :image-size="80" />
        </el-card>
      </el-col>
    </el-row>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { fetchOverview, type OverviewPayload } from "../services/overview";
import { fetchNodes, type NodeItem, type NodeProfile } from "../services/nodes";
import Chart from "../components/Chart.vue";
import { successTrendOption, trendLineOption } from "../components/chartOptions";

type FlatProfile = NodeProfile & { nodeName: string };

const filters = reactive({ profileId: undefined as number | undefined, days: 7 });

const empty: OverviewPayload = {
  gatewayStatus: "unknown",
  runningRuns: 0,
  blockedRuns: 0,
  pendingReviews: 0,
  successRate7d: 0,
  humanTakeoverRate7d: 0,
  cost7dUsd: 0,
  costPerSuccess7d: null,
  topErrorCategory: null,
  topReusedSkill: null,
  memoryConflicts: 0,
  profileHealth: [],
  recentIncidents: [],
  promoteCandidates: [],
  liveTicker: [],
  costTrend: [],
  successTrend: [],
  generatedAt: "",
  budget: {}
};

const payload = ref<OverviewPayload>(empty);
const profiles = ref<FlatProfile[]>([]);

const loadOverview = async () => {
  payload.value = await fetchOverview({ profileId: filters.profileId, days: filters.days });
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

const profileLabel = (profile: FlatProfile) => `${profile.nodeName} · ${profile.displayName}`;

const budgetSummary = computed(() => {
  const bud = payload.value.budget as any;
  if (!bud || typeof bud !== "object" || Object.keys(bud).length === 0) {
    return null;
  }
  return bud;
});

const hasBudgetLimits = computed(() => {
  const b = budgetSummary.value;
  if (!b) return false;
  return b.dailyLimitUsd != null || b.weeklyLimitUsd != null || b.monthlyLimitUsd != null;
});

const budgetSeverity = computed(() => budgetSummary.value?.severity ?? "ok");

const budgetBuckets = computed(() => {
  const b = budgetSummary.value;
  if (!b) return [];
  return [
    { label: "Daily", spend: Number(b.dailySpendUsd ?? 0), limit: b.dailyLimitUsd, utilization: b.dailyUtilization == null ? null : Number(b.dailyUtilization) },
    { label: "Weekly", spend: Number(b.weeklySpendUsd ?? 0), limit: b.weeklyLimitUsd, utilization: b.weeklyUtilization == null ? null : Number(b.weeklyUtilization) },
    { label: "Monthly", spend: Number(b.monthlySpendUsd ?? 0), limit: b.monthlyLimitUsd, utilization: b.monthlyUtilization == null ? null : Number(b.monthlyUtilization) }
  ];
});

const budgetProgressStatus = (utilization: number | null) => {
  if (utilization == null) return undefined;
  if (utilization >= 95) return "exception";
  if (utilization >= 80) return "warning";
  return "success";
};

const budgetAlertType = computed(() => {
  switch (budgetSeverity.value) {
    case "critical":
      return "error";
    case "warning":
      return "warning";
    case "notice":
      return "info";
    default:
      return "success";
  }
});

const budgetAlertText = computed(() => {
  switch (budgetSeverity.value) {
    case "critical":
      return "Budget critical: spending exceeds the highest configured threshold. Consider pausing crons.";
    case "warning":
      return "Budget warning: spending crossed a yellow threshold.";
    case "notice":
      return "Budget notice: starting to use up the configured allowance.";
    default:
      return "Budget healthy.";
  }
});

const successProgressStatus = (value: number) => {
  if (value >= 80) {
    return "success";
  }
  if (value >= 50) {
    return "warning";
  }
  return "exception";
};

const formatTime = (input: string | null) => {
  if (!input) {
    return "-";
  }
  return new Date(input).toLocaleString();
};

const gatewayLabel = computed(() => {
  switch (payload.value.gatewayStatus) {
    case "online":
      return "All nodes online";
    case "degraded":
      return "Some nodes offline";
    case "offline":
      return "Gateway offline";
    default:
      return "No nodes registered";
  }
});

const metricCards = computed(() => [
  { label: "Gateway", value: payload.value.gatewayStatus.toUpperCase(), hint: gatewayLabel.value },
  { label: "Running Runs", value: payload.value.runningRuns, hint: `${payload.value.blockedRuns} blocked` },
  { label: "Pending Reviews", value: payload.value.pendingReviews, hint: `${payload.value.memoryConflicts} memory conflicts` },
  {
    label: `Success Rate (${filters.days}d)`,
    value: `${Number(payload.value.successRate7d || 0).toFixed(1)}%`,
    hint: `Takeover ${Number(payload.value.humanTakeoverRate7d || 0).toFixed(1)}%`
  },
  {
    label: `Spend (${filters.days}d)`,
    value: `$${Number(payload.value.cost7dUsd || 0).toFixed(2)}`,
    hint:
      payload.value.costPerSuccess7d == null
        ? "No successes yet"
        : `Cost / success $${Number(payload.value.costPerSuccess7d).toFixed(4)}`
  },
  { label: "Top Error", value: payload.value.topErrorCategory ?? "-", hint: "Failure root cause" },
  {
    label: "Top Skill",
    value: payload.value.topReusedSkill ?? "—",
    hint: "Will surface once /api/skills is wired"
  },
  {
    label: "Generated",
    value: payload.value.generatedAt ? new Date(payload.value.generatedAt).toLocaleTimeString() : "-",
    hint: "BFF aggregation timestamp"
  }
]);

onMounted(async () => {
  await loadProfiles();
  await loadOverview();
});
</script>

<style scoped>
.overview-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.overview-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.overview-controls {
  display: flex;
  gap: 12px;
}

.metric-row,
.overview-row {
  margin: 0;
}

.metric-row :deep(.el-col) {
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
  gap: 12px;
}

.overview-list-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 14px;
}

.overview-list-title {
  color: #1d4ed8;
  font-weight: 600;
}

.overview-list-meta {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 12px;
}

.budget-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.budget-bucket {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.budget-bucket-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: 13px;
  color: #475569;
}

.budget-meta {
  color: #94a3b8;
  font-size: 12px;
}
</style>
