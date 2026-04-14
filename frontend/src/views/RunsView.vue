<template>
  <section class="page-card">
    <h2>Runs</h2>
    <p>The list is wired to the backend API. It is empty now, but the contract is ready.</p>

    <el-table :data="rows" empty-text="No runs synced yet." stripe>
      <el-table-column prop="id" label="Run ID" width="100" />
      <el-table-column prop="title" label="Title" />
      <el-table-column prop="status" label="Status" width="140">
        <template #default="{ row }">
          <el-tag>{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="blockerReason" label="Blocker" />
    </el-table>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { fetchRuns, type RunSummary } from "../services/runs";

const rows = ref<RunSummary[]>([]);

onMounted(async () => {
  rows.value = await fetchRuns();
});
</script>
