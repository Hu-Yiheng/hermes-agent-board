<template>
  <section class="page-card">
    <h2>Runs</h2>
    <p>Runs are now loaded through the paginated backend endpoint with node/status filtering.</p>

    <div class="runs-toolbar">
      <el-input v-model="filters.keyword" placeholder="Search run title" clearable style="max-width: 240px" />
      <el-select v-model="filters.status" clearable placeholder="Status" style="width: 160px">
        <el-option label="Running" value="RUNNING" />
        <el-option label="Blocked" value="BLOCKED" />
        <el-option label="Failed" value="FAILED" />
        <el-option label="Succeeded" value="SUCCEEDED" />
      </el-select>
      <el-button @click="loadRuns">Apply</el-button>
    </div>

    <el-table :data="rows" empty-text="No runs synced yet." stripe>
      <el-table-column prop="id" label="Run ID" width="100" />
      <el-table-column prop="externalRunId" label="External ID" width="140" />
      <el-table-column prop="title" label="Title" />
      <el-table-column prop="nodeName" label="Node" min-width="160" />
      <el-table-column prop="profileName" label="Profile" min-width="160" />
      <el-table-column prop="status" label="Status" width="140">
        <template #default="{ row }">
          <el-tag>{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="blockerReason" label="Blocker" />
      <el-table-column label="Action" width="120">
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

const rows = ref<RunSummary[]>([]);
const page = ref(0);
const size = ref(20);
const total = ref(0);
const filters = reactive({
  status: "",
  keyword: ""
});

const loadRuns = async () => {
  const response = await fetchRuns({
    page: page.value,
    size: size.value,
    status: filters.status || undefined,
    keyword: filters.keyword || undefined
  });
  rows.value = response.items;
  total.value = response.totalElements;
};

const handlePageChange = async (newPage: number) => {
  page.value = newPage - 1;
  await loadRuns();
};

onMounted(loadRuns);
</script>
