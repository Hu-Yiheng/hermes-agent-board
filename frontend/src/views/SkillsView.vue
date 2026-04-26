<template>
  <section class="page-card skills-page">
    <header class="skills-header">
      <div>
        <h2>Skills</h2>
        <p>Track which Hermes skills are doing real work — and which ones can be retired.</p>
      </div>
      <div class="skills-controls">
        <el-select v-model="filters.profileId" clearable placeholder="All profiles" style="width: 220px" @change="loadSkills">
          <el-option v-for="profile in profiles" :key="profile.id" :label="`${profile.nodeName} · ${profile.displayName}`" :value="profile.id" />
        </el-select>
        <el-select v-model="filters.enabled" clearable placeholder="All states" style="width: 160px">
          <el-option label="Enabled" :value="true" />
          <el-option label="Disabled" :value="false" />
        </el-select>
        <el-button type="primary" @click="loadSkills">Refresh</el-button>
      </div>
    </header>

    <el-row :gutter="16" class="skills-stats">
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Total Skills</div>
          <div class="metric-value">{{ rows.length }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Enabled</div>
          <div class="metric-value">{{ enabledCount }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Total 30d Uses</div>
          <div class="metric-value">{{ totalUses }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Avg Cost Saved</div>
          <div class="metric-value">${{ avgCostSaved.toFixed(4) }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-table :data="filteredRows" empty-text="No skills synced yet." stripe size="small">
      <el-table-column prop="name" label="Skill" min-width="200">
        <template #default="{ row }">
          <strong>{{ row.name }}</strong>
          <p class="row-meta">{{ row.category }} · {{ row.sourceType }}</p>
        </template>
      </el-table-column>
      <el-table-column prop="profileName" label="Profile" min-width="160" />
      <el-table-column label="State" width="120">
        <template #default="{ row }">
          <el-switch :model-value="row.enabled" @change="toggle(row)" />
        </template>
      </el-table-column>
      <el-table-column label="Version" width="100" prop="version" />
      <el-table-column label="7d uses" width="100" prop="useCount7d" />
      <el-table-column label="30d uses" width="110" prop="useCount30d" />
      <el-table-column label="30d Success" width="180">
        <template #default="{ row }">
          <el-progress
            v-if="row.successRate30d != null"
            :percentage="Number(row.successRate30d)"
            :stroke-width="10"
          />
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="Saved" width="180">
        <template #default="{ row }">
          {{ row.avgDurationSavedSec != null ? `${row.avgDurationSavedSec}s` : "-" }}
          <span v-if="row.avgCostSavedUsd != null"> · ${{ Number(row.avgCostSavedUsd).toFixed(4) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="Last Used" width="180">
        <template #default="{ row }">{{ formatTime(row.lastUsedAt) }}</template>
      </el-table-column>
      <el-table-column label="Action" width="160" fixed="right">
        <template #default="{ row }">
          <el-button text type="primary" @click="openVersions(row)">Versions</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="versionDrawer" :title="`${selected?.name || ''} versions`" size="420px">
      <el-table :data="versions" empty-text="No version history available." size="small">
        <el-table-column prop="version" label="Version" width="100" />
        <el-table-column prop="updatedAt" label="Updated" width="180">
          <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column prop="summary" label="Summary" />
      </el-table>
    </el-drawer>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import {
  fetchSkillVersions,
  fetchSkills,
  toggleSkill,
  type SkillItem,
  type SkillVersion
} from "../services/skills";
import { fetchNodes, type NodeItem, type NodeProfile } from "../services/nodes";

type FlatProfile = NodeProfile & { nodeName: string };

const rows = ref<SkillItem[]>([]);
const profiles = ref<FlatProfile[]>([]);
const versions = ref<SkillVersion[]>([]);
const versionDrawer = ref(false);
const selected = ref<SkillItem | null>(null);
const filters = reactive({ profileId: undefined as number | undefined, enabled: undefined as boolean | undefined });

const filteredRows = computed(() => {
  return rows.value.filter((row) => filters.enabled === undefined || row.enabled === filters.enabled);
});

const enabledCount = computed(() => rows.value.filter((row) => row.enabled).length);
const totalUses = computed(() => rows.value.reduce((acc, row) => acc + (row.useCount30d || 0), 0));
const avgCostSaved = computed(() => {
  const values = rows.value.map((row) => Number(row.avgCostSavedUsd || 0));
  if (!values.length) {
    return 0;
  }
  const sum = values.reduce((acc, value) => acc + value, 0);
  return sum / values.length;
});

const loadSkills = async () => {
  rows.value = await fetchSkills(filters.profileId);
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

const toggle = async (skill: SkillItem) => {
  try {
    await toggleSkill(skill.id);
    ElMessage.success(`Skill ${skill.enabled ? "disabled" : "enabled"}`);
    await loadSkills();
  } catch {
    ElMessage.error("Failed to toggle skill");
  }
};

const openVersions = async (skill: SkillItem) => {
  selected.value = skill;
  versions.value = await fetchSkillVersions(skill.id);
  versionDrawer.value = true;
};

const formatTime = (input: string | null) => {
  if (!input) {
    return "-";
  }
  return new Date(input).toLocaleString();
};

onMounted(async () => {
  await loadProfiles();
  await loadSkills();
});
</script>

<style scoped>
.skills-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.skills-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.skills-controls {
  display: flex;
  gap: 12px;
}

.skills-stats :deep(.el-col) {
  margin-bottom: 12px;
}

.row-meta {
  margin: 4px 0 0;
  font-size: 12px;
  color: #6b7c8d;
}
</style>
