<template>
  <section class="page-card">
    <h2>Memory</h2>
    <p>Memory entries can now be reviewed, updated, and archived.</p>

    <el-table :data="rows" empty-text="No memory entries yet." stripe>
      <el-table-column prop="profileName" label="Profile" width="180" />
      <el-table-column prop="content" label="Content" min-width="260" />
      <el-table-column prop="status" label="Status" width="140" />
      <el-table-column prop="source" label="Source" width="140" />
      <el-table-column label="Actions" width="220">
        <template #default="{ row }">
          <el-button text type="primary" @click="editEntry(row)">Edit</el-button>
          <el-button text type="danger" @click="archive(row.id)">Archive</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogOpen" title="Edit Memory" width="540px">
      <el-form label-position="top">
        <el-form-item label="Content">
          <el-input v-model="draft.content" type="textarea" />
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
import { onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import { archiveMemoryEntry, fetchMemoryEntries, updateMemoryEntry, type MemoryEntry } from "../services/memory";

const rows = ref<MemoryEntry[]>([]);
const dialogOpen = ref(false);
const editingId = ref<number | null>(null);
const draft = reactive({
  content: "",
  status: "ACTIVE"
});

const loadMemory = async () => {
  rows.value = await fetchMemoryEntries();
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

onMounted(loadMemory);
</script>
