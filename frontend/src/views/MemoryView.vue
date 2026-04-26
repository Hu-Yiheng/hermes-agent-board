<template>
  <section class="page-card memory-page">
    <header class="memory-header">
      <div>
        <h2>Memory</h2>
        <p>Long-term memory recall is most useful when it stays curated. Filter by status, edit, and prune what no longer earns its keep.</p>
      </div>
      <div class="memory-controls">
        <el-select v-model="statusFilter" clearable placeholder="All" style="width: 160px" @change="loadMemory">
          <el-option label="Active" value="ACTIVE" />
          <el-option label="Conflict" value="CONFLICT" />
          <el-option label="Archived" value="ARCHIVED" />
        </el-select>
        <el-button type="primary" @click="loadMemory">Refresh</el-button>
      </div>
    </header>

    <el-row :gutter="16" class="memory-stats">
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Active</div>
          <div class="metric-value">{{ totals.active }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Conflict</div>
          <div class="metric-value">{{ totals.conflict }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Archived</div>
          <div class="metric-value">{{ totals.archived }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="metric-label">Stale</div>
          <div class="metric-value">{{ totals.stale }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-table :data="rows" empty-text="No memory entries yet." stripe size="small">
      <el-table-column prop="profileName" label="Profile" min-width="160" />
      <el-table-column prop="content" label="Content" min-width="280">
        <template #default="{ row }">
          <span :class="{ 'memory-pinned': row.pinned, 'memory-stale': row.stale }">{{ row.content }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="Status" width="160">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">{{ row.status }}</el-tag>
          <el-tag v-if="row.pinned" type="success" size="small" style="margin-left: 4px">Pinned</el-tag>
          <el-tag v-if="row.stale" type="warning" size="small" style="margin-left: 4px">Stale</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="Hits 30d" width="110" prop="hitCount30d" />
      <el-table-column label="Score" width="120">
        <template #default="{ row }">{{ row.usefulnessScore == null ? "-" : Number(row.usefulnessScore).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="Last Hit" width="180">
        <template #default="{ row }">{{ formatTime(row.lastHitAt) }}</template>
      </el-table-column>
      <el-table-column label="Source" width="120" prop="source" />
      <el-table-column label="Actions" width="280" fixed="right">
        <template #default="{ row }">
          <el-button text type="primary" @click="editEntry(row)">Edit</el-button>
          <el-button text @click="togglePin(row)">{{ row.pinned ? "Unpin" : "Pin" }}</el-button>
          <el-button text type="danger" :disabled="row.status === 'ARCHIVED'" @click="archive(row.id)">Archive</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogOpen" title="Edit Memory" width="540px">
      <el-form label-position="top">
        <el-form-item label="Content">
          <el-input v-model="draft.content" type="textarea" :rows="5" />
        </el-form-item>
        <el-form-item label="Status">
          <el-select v-model="draft.status">
            <el-option label="Active" value="ACTIVE" />
            <el-option label="Conflict" value="CONFLICT" />
            <el-option label="Archived" value="ARCHIVED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">Cancel</el-button>
        <el-button type="primary" @click="saveEntry">Save</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import {
  archiveMemoryEntry,
  fetchMemoryEntries,
  pinMemoryEntry,
  unpinMemoryEntry,
  updateMemoryEntry,
  type MemoryEntry
} from "../services/memory";

const rows = ref<MemoryEntry[]>([]);
const dialogOpen = ref(false);
const editingId = ref<number | null>(null);
const statusFilter = ref<string>("");
const draft = reactive({ content: "", status: "ACTIVE" });

const totals = computed(() => {
  return rows.value.reduce(
    (acc, entry) => {
      const status = entry.status?.toLowerCase() ?? "active";
      if (status === "active") {
        acc.active += 1;
      } else if (status === "conflict") {
        acc.conflict += 1;
      } else {
        acc.archived += 1;
      }
      if (entry.stale) {
        acc.stale += 1;
      }
      return acc;
    },
    { active: 0, conflict: 0, archived: 0, stale: 0 }
  );
});

const loadMemory = async () => {
  rows.value = await fetchMemoryEntries(statusFilter.value || undefined);
};

const editEntry = (entry: MemoryEntry) => {
  editingId.value = entry.id;
  draft.content = entry.content;
  draft.status = entry.status;
  dialogOpen.value = true;
};

const saveEntry = async () => {
  if (!editingId.value) {
    return;
  }
  await updateMemoryEntry(editingId.value, { content: draft.content, status: draft.status });
  ElMessage.success("Memory entry updated");
  dialogOpen.value = false;
  await loadMemory();
};

const archive = async (memoryId: number) => {
  await archiveMemoryEntry(memoryId);
  ElMessage.success("Memory entry archived");
  await loadMemory();
};

const togglePin = async (entry: MemoryEntry) => {
  if (entry.pinned) {
    await unpinMemoryEntry(entry.id);
    ElMessage.success("Unpinned");
  } else {
    await pinMemoryEntry(entry.id);
    ElMessage.success("Pinned");
  }
  await loadMemory();
};

const statusTagType = (status: string) => {
  switch (status) {
    case "ACTIVE":
      return "success";
    case "CONFLICT":
      return "warning";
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

onMounted(loadMemory);
</script>

<style scoped>
.memory-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.memory-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.memory-controls {
  display: flex;
  gap: 12px;
}

.memory-stats :deep(.el-col) {
  margin-bottom: 12px;
}

.memory-pinned {
  font-weight: 600;
}

.memory-stale {
  color: #b45309;
}
</style>
