<template>
  <section class="page-card run-detail-page">
    <header class="run-detail-header">
      <div>
        <h2>{{ detail.title || "Run" }}</h2>
        <p class="run-detail-subtitle">
          <el-tag :type="statusTagType(detail.status)">{{ detail.status }}</el-tag>
          <span>· {{ detail.profileName || "-" }} on {{ detail.sourceNode || "-" }}</span>
          <el-tag v-if="detail.needsReview" type="warning" size="small">Needs Review</el-tag>
          <el-tag v-if="livePolling" type="warning" size="small">Live (auto-refresh)</el-tag>
        </p>
        <p v-if="detail.parentExternalRunId" class="run-detail-subtitle">
          <span>↩</span>
          <RouterLink v-if="detail.parentRunId" :to="`/runs/${detail.parentRunId}`">parent run · {{ detail.parentExternalRunId }}</RouterLink>
          <span v-else class="run-detail-meta">parent {{ detail.parentExternalRunId }} (not synced yet)</span>
        </p>
      </div>
      <div class="run-detail-actions">
        <el-button
          :disabled="detail.status !== 'SUCCEEDED'"
          type="success"
          @click="openPromote"
        >Promote to Cron</el-button>
        <el-button :disabled="!detail.checkpoints.length" @click="rollbackLatest">Rollback Last Checkpoint</el-button>
        <el-button type="primary" @click="reload">Refresh</el-button>
      </div>

      <el-dialog v-model="promoteOpen" title="Promote run to cron" width="540px">
        <el-form label-position="top">
          <el-form-item label="Cron name">
            <el-input v-model="promoteForm.name" placeholder="e.g. daily-summary" />
          </el-form-item>
          <el-form-item label="Schedule (cron expression)">
            <el-input v-model="promoteForm.schedule" placeholder="0 9 * * *" />
          </el-form-item>
          <el-form-item label="Delivery target">
            <el-input v-model="promoteForm.deliver" placeholder="local" />
          </el-form-item>
          <el-form-item label="Prompt (leave empty to derive from run)">
            <el-input v-model="promoteForm.prompt" type="textarea" :rows="4" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="promoteOpen = false">Cancel</el-button>
          <el-button type="primary" :loading="promoting" @click="submitPromote">Create cron</el-button>
        </template>
      </el-dialog>
    </header>

    <el-row :gutter="16" class="metric-row">
      <el-col v-for="card in summaryCards" :key="card.label" :span="6">
        <el-card shadow="hover" :body-style="{ padding: '14px' }">
          <div class="metric-label">{{ card.label }}</div>
          <div class="metric-value">{{ card.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-descriptions :column="2" border style="margin-top: 16px">
      <el-descriptions-item label="External ID">{{ detail.externalRunId }}</el-descriptions-item>
      <el-descriptions-item label="Source Platform">{{ detail.sourcePlatform || "-" }}</el-descriptions-item>
      <el-descriptions-item label="Failure Stage">{{ detail.failureStage || "-" }}</el-descriptions-item>
      <el-descriptions-item label="Root Cause">{{ detail.rootCauseCategory || "-" }}</el-descriptions-item>
      <el-descriptions-item label="Started">{{ formatTime(detail.startedAt) }}</el-descriptions-item>
      <el-descriptions-item label="Finished">{{ formatTime(detail.finishedAt) }}</el-descriptions-item>
      <el-descriptions-item label="Blocker" :span="2">{{ detail.blockerReason || "-" }}</el-descriptions-item>
    </el-descriptions>

    <el-tabs style="margin-top: 24px">
      <el-tab-pane label="Timeline">
        <el-timeline>
          <el-timeline-item
            v-for="item in detail.timeline"
            :key="`${item.timestamp}-${item.message}`"
            :timestamp="item.timestamp || undefined"
          >
            <strong>{{ item.category }}</strong> · {{ item.message }}
          </el-timeline-item>
        </el-timeline>
      </el-tab-pane>
      <el-tab-pane label="Logs">
        <el-table :data="detail.logs" empty-text="No logs available." size="small">
          <el-table-column prop="timestamp" label="Timestamp" width="220" />
          <el-table-column prop="level" label="Level" width="120" />
          <el-table-column prop="message" label="Message" />
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="Checkpoints">
        <el-table :data="detail.checkpoints" empty-text="No checkpoints available." size="small">
          <el-table-column prop="checkpointId" label="Checkpoint ID" width="200" />
          <el-table-column prop="createdAt" label="Created" width="220" />
          <el-table-column prop="summary" label="Summary" />
          <el-table-column label="Action" width="160" fixed="right">
            <template #default="{ row }">
              <el-button text type="primary" @click="rollback(row.checkpointId)">Rollback</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane :label="`Child Runs (${detail.childRuns?.length ?? 0})`">
        <el-table :data="detail.childRuns" empty-text="This run did not delegate to sub-agents." size="small">
          <el-table-column label="Child" min-width="220">
            <template #default="{ row }">
              <RouterLink :to="`/runs/${row.id}`">{{ row.title || row.externalRunId }}</RouterLink>
              <p class="run-detail-meta">{{ row.externalRunId }}</p>
            </template>
          </el-table-column>
          <el-table-column label="Status" width="120">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row.status)" size="small">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="model" label="Model" width="140" />
          <el-table-column label="Duration" width="120">
            <template #default="{ row }">{{ formatDuration(row.durationMs) }}</template>
          </el-table-column>
          <el-table-column label="Cost" width="120">
            <template #default="{ row }">${{ Number(row.estimatedCostUsd || 0).toFixed(4) }}</template>
          </el-table-column>
          <el-table-column label="Started" width="200">
            <template #default="{ row }">{{ formatTime(row.startedAt) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane :label="`Scores (${scores.length})`">
        <div class="score-panel">
          <div class="score-input">
            <el-rate v-model="manualScoreValue" :max="5" allow-half show-score :colors="['#f97316', '#facc15', '#22c55e']" />
            <el-input v-model="manualComment" placeholder="Optional comment" size="small" style="max-width: 320px" />
            <el-button type="primary" :loading="savingManual" :disabled="manualScoreValue <= 0" @click="submitManual">Save score</el-button>
          </div>
          <div class="score-eval">
            <span class="score-label">LLM-as-judge:</span>
            <el-button v-for="metric in metrics" :key="metric" :loading="evalRunning === metric" :disabled="evalRunning !== null" @click="runEvaluation(metric)">
              Evaluate {{ metric }}
            </el-button>
            <span class="score-helper">Each evaluation spends ~one Hermes run worth of tokens.</span>
          </div>
          <el-table :data="scores" empty-text="No scores yet." size="small">
            <el-table-column label="Score" width="120">
              <template #default="{ row }">
                <strong>{{ Number(row.score).toFixed(1) }}</strong> <small>/5</small>
              </template>
            </el-table-column>
            <el-table-column label="Metric" prop="metric" width="140" />
            <el-table-column label="Scorer" prop="scorer" width="180" />
            <el-table-column label="Comment">
              <template #default="{ row }">
                <span v-if="row.comment">{{ row.comment }}</span>
                <span v-else class="run-detail-meta">—</span>
              </template>
            </el-table-column>
            <el-table-column label="When" width="200">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>
      <el-tab-pane label="Actions">
        <el-alert type="info" show-icon :closable="false">
          Retry / promote / mark root cause flow stubs are wired through the Board and Review APIs. Use those pages for full workflows.
        </el-alert>
      </el-tab-pane>
    </el-tabs>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { fetchRunDetail, promoteRun, rollbackCheckpoint, type RunDetail } from "../services/runs";
import { evaluateRun, fetchRunScores, fetchSupportedMetrics, submitRunScore, type RunScore } from "../services/scoring";

const scores = ref<RunScore[]>([]);
const metrics = ref<string[]>([]);
const manualScoreValue = ref(0);
const manualComment = ref("");
const savingManual = ref(false);
const evalRunning = ref<string | null>(null);

const loadScores = async () => {
  const runId = Number(route.params.runId || 0);
  if (!runId) return;
  try {
    const [items, supported] = await Promise.all([
      fetchRunScores(runId),
      fetchSupportedMetrics(runId)
    ]);
    scores.value = items;
    metrics.value = supported;
  } catch {
    // ignore — endpoint failure shouldn't break the rest of the page
  }
};

const submitManual = async () => {
  const runId = Number(route.params.runId || 0);
  if (!runId || manualScoreValue.value <= 0) return;
  savingManual.value = true;
  try {
    await submitRunScore(runId, {
      score: manualScoreValue.value,
      metric: "manual",
      comment: manualComment.value || undefined
    });
    ElMessage.success("Score saved");
    manualScoreValue.value = 0;
    manualComment.value = "";
    await loadScores();
  } catch (error: any) {
    ElMessage.error(`Save failed: ${error?.response?.data?.message || error?.message || "unknown"}`);
  } finally {
    savingManual.value = false;
  }
};

const runEvaluation = async (metric: string) => {
  const runId = Number(route.params.runId || 0);
  if (!runId) return;
  evalRunning.value = metric;
  try {
    const score = await evaluateRun(runId, metric);
    ElMessage.success(`${metric} score = ${Number(score.score).toFixed(1)}`);
    await loadScores();
  } catch (error: any) {
    ElMessage.error(`Evaluation failed: ${error?.response?.data?.message || error?.message || "unknown"}`);
  } finally {
    evalRunning.value = null;
  }
};

const router = useRouter();
const livePolling = ref(false);
let pollHandle: ReturnType<typeof setInterval> | null = null;
const promoteOpen = ref(false);
const promoting = ref(false);
const promoteForm = ref({ name: "", schedule: "0 9 * * *", deliver: "local", prompt: "" });

const openPromote = () => {
  promoteForm.value = {
    name: `promoted-${detail.value.externalRunId.slice(0, 12)}`,
    schedule: "0 9 * * *",
    deliver: "local",
    prompt: ""
  };
  promoteOpen.value = true;
};

const submitPromote = async () => {
  promoting.value = true;
  try {
    const result = await promoteRun(detail.value.id, {
      name: promoteForm.value.name,
      schedule: promoteForm.value.schedule,
      deliver: promoteForm.value.deliver,
      prompt: promoteForm.value.prompt || undefined
    });
    ElMessage.success(`Created Hermes cron ${result.name} (${result.externalJobId})`);
    promoteOpen.value = false;
    await router.push("/automations");
  } catch (error: any) {
    const message = error?.response?.data?.message || error?.message || "Hermes refused the promotion";
    ElMessage.error(`Promote failed: ${message}`);
  } finally {
    promoting.value = false;
  }
};

const route = useRoute();
const detail = ref<RunDetail>({
  id: Number(route.params.runId || 0),
  externalRunId: "",
  title: "Loading run...",
  status: "UNKNOWN",
  blockerReason: null,
  sourceNode: null,
  profileName: null,
  sourcePlatform: null,
  model: null,
  provider: null,
  durationMs: null,
  toolCallCount: null,
  childRunCount: null,
  estimatedCostUsd: null,
  failureStage: null,
  rootCauseCategory: null,
  hasCheckpoint: false,
  needsReview: false,
  startedAt: null,
  finishedAt: null,
  parentExternalRunId: null,
  parentRunId: null,
  syncedAt: "",
  timeline: [],
  logs: [],
  checkpoints: [],
  childRuns: []
});

const summaryCards = computed(() => [
  {
    label: "Model",
    value: detail.value.model
      ? `${detail.value.model}${detail.value.provider ? ` · ${detail.value.provider}` : ""}`
      : "-"
  },
  { label: "Duration", value: formatDuration(detail.value.durationMs) },
  {
    label: "Cost (USD)",
    value: detail.value.estimatedCostUsd == null ? "-" : `$${Number(detail.value.estimatedCostUsd).toFixed(4)}`
  },
  {
    label: "Tool / Child",
    value: `${detail.value.toolCallCount ?? 0} · ${detail.value.childRunCount ?? 0}`
  }
]);

const reload = async (refresh = false) => {
  const runId = String(route.params.runId || "1");
  detail.value = await fetchRunDetail(runId, refresh);
};

const stopPolling = () => {
  if (pollHandle) {
    clearInterval(pollHandle);
    pollHandle = null;
  }
  livePolling.value = false;
};

const ensurePolling = () => {
  if (detail.value.status === "RUNNING") {
    if (!pollHandle) {
      livePolling.value = true;
      pollHandle = setInterval(() => {
        reload(true).catch(() => undefined);
      }, 4000);
    }
  } else {
    stopPolling();
  }
};

watch(() => detail.value.status, ensurePolling);
onUnmounted(stopPolling);
watch(() => route.params.runId, async () => {
  stopPolling();
  await reload();
});

const rollback = async (checkpointId: string) => {
  try {
    await ElMessageBox.confirm(`Rollback checkpoint ${checkpointId}?`, "Confirm", { type: "warning" });
  } catch {
    return;
  }
  try {
    await rollbackCheckpoint(detail.value.id, checkpointId);
    ElMessage.success("Rollback request sent to Hermes");
  } catch {
    ElMessage.error("Failed to call Hermes rollback endpoint");
  }
};

const rollbackLatest = async () => {
  if (!detail.value.checkpoints.length) {
    return;
  }
  await rollback(detail.value.checkpoints[detail.value.checkpoints.length - 1].checkpointId);
};

const statusTagType = (status: string) => {
  switch (status) {
    case "SUCCEEDED":
      return "success";
    case "FAILED":
      return "danger";
    case "BLOCKED":
      return "warning";
    default:
      return "info";
  }
};

const formatDuration = (ms: number | null) => {
  if (!ms) {
    return "-";
  }
  const seconds = Math.round(ms / 1000);
  if (seconds < 60) {
    return `${seconds}s`;
  }
  const minutes = Math.floor(seconds / 60);
  const remainder = seconds % 60;
  return `${minutes}m ${remainder}s`;
};

const formatTime = (input: string | null) => {
  if (!input) {
    return "-";
  }
  return new Date(input).toLocaleString();
};

onMounted(async () => {
  await reload();
  await loadScores();
});
</script>

<style scoped>
.run-detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.run-detail-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.run-detail-subtitle {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #5f7287;
  font-size: 13px;
}

.run-detail-actions {
  display: flex;
  gap: 12px;
}

.run-detail-meta {
  margin: 4px 0 0;
  color: #6b7c8d;
  font-size: 12px;
}

.score-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.score-input,
.score-eval {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.score-label {
  font-weight: 600;
  color: #475569;
}

.score-helper {
  color: #94a3b8;
  font-size: 12px;
}

.metric-row :deep(.el-col) {
  margin-bottom: 12px;
}
</style>
