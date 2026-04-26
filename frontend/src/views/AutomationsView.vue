<template>
  <section class="page-card automations-page">
    <header class="automations-header">
      <div>
        <h2>Automations</h2>
        <p>Cron jobs and recurring agents — track schedule, ROI, and pause noisy or broken ones.</p>
      </div>
      <div class="automations-controls">
        <el-select v-model="filters.profileId" clearable placeholder="All profiles" style="width: 220px" @change="loadAutomations">
          <el-option v-for="profile in profiles" :key="profile.id" :label="`${profile.nodeName} · ${profile.displayName}`" :value="profile.id" />
        </el-select>
        <el-button @click="loadAutomations">Refresh</el-button>
        <el-button type="primary" @click="openCreate">New Automation</el-button>
      </div>
    </header>

    <el-row :gutter="16" class="automations-stats">
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Total</div>
          <div class="metric-value">{{ rows.length }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Active</div>
          <div class="metric-value">{{ stateCount("ACTIVE") }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Paused</div>
          <div class="metric-value">{{ stateCount("PAUSED") }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Blocked</div>
          <div class="metric-value">{{ stateCount("BLOCKED") }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-table :data="rows" empty-text="No automations yet." stripe size="small">
      <el-table-column prop="name" label="Name" min-width="200">
        <template #default="{ row }">
          <strong>{{ row.name }}</strong>
          <p class="row-meta">{{ row.profileName || "-" }}</p>
        </template>
      </el-table-column>
      <el-table-column prop="schedule" label="Schedule" width="160" />
      <el-table-column label="State" width="140">
        <template #default="{ row }">
          <el-tag :type="stateTagType(row.state)" size="small">{{ row.state }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="Last Run" width="180">
        <template #default="{ row }">{{ formatTime(row.lastRunAt) }}</template>
      </el-table-column>
      <el-table-column label="Next Run" width="180">
        <template #default="{ row }">{{ formatTime(row.nextRunAt) }}</template>
      </el-table-column>
      <el-table-column label="Success" width="160">
        <template #default="{ row }">
          <el-progress v-if="row.successRate30d != null" :percentage="Number(row.successRate30d)" :stroke-width="10" />
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="Avg Cost" width="120">
        <template #default="{ row }">${{ Number(row.avgCostUsd || 0).toFixed(4) }}</template>
      </el-table-column>
      <el-table-column label="Health" width="220">
        <template #default="{ row }">
          <el-tooltip placement="top" :content="`Self-contained ${row.selfContainedScore ?? '-'} · Delivery ${row.deliveryHealth ?? '-'} · Overlap ${row.overlapRisk ?? '-'}`">
            <div class="automation-health">
              <span>{{ row.selfContainedScore ?? "-" }}</span>
              <span>{{ row.deliveryHealth ?? "-" }}</span>
              <span>{{ row.overlapRisk ?? "-" }}</span>
            </div>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="Actions" width="320" fixed="right">
        <template #default="{ row }">
          <el-button text type="primary" @click="trigger(row)">Trigger</el-button>
          <el-button v-if="row.state === 'ACTIVE'" text type="warning" @click="pause(row)">Pause</el-button>
          <el-button v-else text type="success" @click="resume(row)">Resume</el-button>
          <el-button text type="danger" @click="remove(row)">Delete</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="createDrawer" title="Create Automation" size="480px">
      <el-form label-position="top">
        <el-form-item label="Profile">
          <el-select v-model="form.profileId" placeholder="Select profile" style="width: 100%">
            <el-option v-for="profile in profiles" :key="profile.id" :label="`${profile.nodeName} · ${profile.displayName}`" :value="profile.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="Name">
          <el-input v-model="form.name" placeholder="Server check" />
        </el-form-item>
        <el-form-item label="Schedule">
          <el-input v-model="form.schedule" placeholder="*/30 * * * *" />
        </el-form-item>
        <el-form-item label="Prompt">
          <el-input v-model="form.prompt" type="textarea" :rows="5" placeholder="Self-contained instructions" />
        </el-form-item>
        <el-form-item label="Delivery">
          <el-input v-model="form.deliver" placeholder="local" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="drawer-actions">
          <el-button @click="createDrawer = false">Cancel</el-button>
          <el-button type="primary" :loading="saving" @click="submit">Create</el-button>
        </div>
      </template>
    </el-drawer>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  createAutomation,
  deleteAutomation,
  fetchAutomations,
  pauseAutomation,
  resumeAutomation,
  triggerAutomation,
  type AutomationItem
} from "../services/automations";
import { fetchNodes, type NodeItem, type NodeProfile } from "../services/nodes";

type FlatProfile = NodeProfile & { nodeName: string };

const rows = ref<AutomationItem[]>([]);
const profiles = ref<FlatProfile[]>([]);
const filters = reactive({ profileId: undefined as number | undefined });
const createDrawer = ref(false);
const saving = ref(false);
const form = reactive({
  profileId: 0,
  name: "",
  schedule: "*/30 * * * *",
  prompt: "",
  deliver: "local"
});

const loadAutomations = async () => {
  rows.value = await fetchAutomations(filters.profileId);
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

const openCreate = () => {
  form.profileId = profiles.value[0]?.id ?? 0;
  form.name = "";
  form.schedule = "*/30 * * * *";
  form.prompt = "";
  form.deliver = "local";
  createDrawer.value = true;
};

const submit = async () => {
  if (!form.profileId) {
    ElMessage.error("Profile is required");
    return;
  }
  saving.value = true;
  try {
    await createAutomation({
      profileId: form.profileId,
      name: form.name,
      schedule: form.schedule,
      prompt: form.prompt || undefined,
      deliver: form.deliver || undefined
    });
    ElMessage.success("Automation created");
    createDrawer.value = false;
    await loadAutomations();
  } catch {
    ElMessage.error("Failed to create automation");
  } finally {
    saving.value = false;
  }
};

const trigger = async (automation: AutomationItem) => {
  try {
    await triggerAutomation(automation.id);
    ElMessage.success("Trigger requested");
    await loadAutomations();
  } catch {
    ElMessage.error("Failed to trigger");
  }
};

const pause = async (automation: AutomationItem) => {
  try {
    await pauseAutomation(automation.id);
    ElMessage.success("Paused");
    await loadAutomations();
  } catch {
    ElMessage.error("Failed to pause");
  }
};

const resume = async (automation: AutomationItem) => {
  try {
    await resumeAutomation(automation.id);
    ElMessage.success("Resumed");
    await loadAutomations();
  } catch {
    ElMessage.error("Failed to resume");
  }
};

const remove = async (automation: AutomationItem) => {
  try {
    await ElMessageBox.confirm(`Delete automation "${automation.name}"? This also removes the cron job from Hermes.`, "Confirm", {
      type: "warning"
    });
  } catch {
    return;
  }
  try {
    await deleteAutomation(automation.id);
    ElMessage.success("Automation deleted");
    await loadAutomations();
  } catch (error: any) {
    const message = error?.response?.data?.message || error?.message || "Hermes refused the delete";
    ElMessage.error(`Delete failed: ${message}`);
  }
};

const stateCount = (state: string) => rows.value.filter((row) => row.state === state).length;

const stateTagType = (state: string) => {
  switch (state) {
    case "ACTIVE":
      return "success";
    case "PAUSED":
      return "warning";
    case "BLOCKED":
      return "danger";
    default:
      return "info";
  }
};

const formatTime = (input: string | null) => {
  if (!input) {
    return "-";
  }
  return new Date(input).toLocaleString();
};

onMounted(async () => {
  await loadProfiles();
  await loadAutomations();
});
</script>

<style scoped>
.automations-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.automations-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.automations-controls {
  display: flex;
  gap: 12px;
}

.automations-stats :deep(.el-col) {
  margin-bottom: 12px;
}

.row-meta {
  margin: 4px 0 0;
  font-size: 12px;
  color: #6b7c8d;
}

.automation-health {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: #475569;
}

.automation-health span {
  flex: 1;
  text-align: center;
  padding: 4px 6px;
  border-radius: 6px;
  background: rgba(148, 163, 184, 0.18);
}
</style>
