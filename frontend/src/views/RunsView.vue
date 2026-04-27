<template>
  <section class="page-card runs-page">
    <header class="runs-header">
      <div>
        <h2>Runs</h2>
        <p>Filtered, paginated run inventory with cost, model and review status.</p>
      </div>
      <el-button type="primary" @click="quickRunOpen = true">Quick Run</el-button>
    </header>

    <QuickRunDialog v-model="quickRunOpen" :default-profile-id="filters.profileId" />

    <div class="runs-toolbar">
      <el-input v-model="filters.keyword" placeholder="Search title" clearable style="max-width: 220px" />
      <el-select v-model="filters.profileId" clearable placeholder="Profile" style="width: 220px">
        <el-option v-for="profile in profiles" :key="profile.id" :label="`${profile.nodeName} · ${profile.displayName}`" :value="profile.id" />
      </el-select>
      <el-select v-model="filters.status" clearable placeholder="Status" style="width: 160px">
        <el-option label="Running" value="RUNNING" />
        <el-option label="Blocked" value="BLOCKED" />
        <el-option label="Failed" value="FAILED" />
        <el-option label="Succeeded" value="SUCCEEDED" />
      </el-select>
      <el-checkbox v-model="filters.needsReview">Needs Review</el-checkbox>
      <el-button type="primary" @click="resetAndLoad">Apply</el-button>
    </div>

    <el-table :data="rows" empty-text="No runs synced yet." stripe size="small">
      <el-table-column prop="externalRunId" label="External ID" width="160" />
      <el-table-column prop="title" label="Title" min-width="220">
        <template #default="{ row }">
          <RouterLink :to="`/runs/${row.id}`">{{ row.title }}</RouterLink>
          <p v-if="row.blockerReason" class="run-row-meta">{{ row.blockerReason }}</p>
        </template>
      </el-table-column>
      <el-table-column prop="profileName" label="Profile" min-width="160">
        <template #default="{ row }">
          <strong>{{ row.profileName || "-" }}</strong>
          <p class="run-row-meta">{{ row.nodeName || "-" }}</p>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="Status" width="140">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">{{ row.status }}</el-tag>
          <el-tag v-if="row.needsReview" type="warning" size="small" style="margin-left: 4px">Review</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="model" label="Model" width="160">
        <template #default="{ row }">
          {{ row.model || "-" }}
          <p v-if="row.provider" class="run-row-meta">{{ row.provider }}</p>
        </template>
      </el-table-column>
      <el-table-column label="Duration" width="120">
        <template #default="{ row }">{{ formatDuration(row.durationMs) }}</template>
      </el-table-column>
      <el-table-column label="Cost" width="100">
        <template #default="{ row }">${{ Number(row.estimatedCostUsd || 0).toFixed(4) }}</template>
      </el-table-column>
      <el-table-column label="Tools" width="80" prop="toolCallCount" />
      <el-table-column label="Children" width="90" prop="childRunCount" />
      <el-table-column label="Updated" width="180">
        <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
      </el-table-column>
      <el-table-column label="Action" width="120" fixed="right">
        <template #default="{ row }">
          <RouterLink :to="`/runs/${row.id}`">Open</RouterLink>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      style="margin-top: 16px"
      background
      layout="prev, pager, next, total"
      :current-page="page + 1"
      :page-size="size"
      :total="total"
      @current-change="handlePageChange"
    />
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { fetchRuns, type RunSummary } from "../services/runs";
import { fetchNodes, type NodeItem, type NodeProfile } from "../services/nodes";
import QuickRunDialog from "./QuickRunDialog.vue";

const quickRunOpen = ref(false);

type FlatProfile = NodeProfile & { nodeName: string };

const rows = ref<RunSummary[]>([]);
const profiles = ref<FlatProfile[]>([]);
const page = ref(0);
const size = ref(20);
const total = ref(0);
const filters = reactive({
  status: "",
  keyword: "",
  profileId: undefined as number | undefined,
  needsReview: false
});

const loadRuns = async () => {
  const response = await fetchRuns({
    page: page.value,
    size: size.value,
    status: filters.status || undefined,
    keyword: filters.keyword || undefined,
    profileId: filters.profileId,
    needsReview: filters.needsReview ? true : undefined
  });
  rows.value = response.items;
  total.value = response.totalElements;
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

const resetAndLoad = async () => {
  page.value = 0;
  await loadRuns();
};

const handlePageChange = async (newPage: number) => {
  page.value = newPage - 1;
  await loadRuns();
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
  await loadProfiles();
  await loadRuns();
});
</script>

<style scoped>
.runs-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.runs-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.run-row-meta {
  margin: 2px 0 0;
  font-size: 12px;
  color: #6b7c8d;
}
</style>
