<template>
  <section class="page-card">
    <h2>Run Detail</h2>
    <p>Each run detail now resolves through the backend route parameter API.</p>

    <el-descriptions :column="2" border>
      <el-descriptions-item label="Run ID">{{ detail.id }}</el-descriptions-item>
      <el-descriptions-item label="External ID">{{ detail.externalRunId }}</el-descriptions-item>
      <el-descriptions-item label="Status">{{ detail.status }}</el-descriptions-item>
      <el-descriptions-item label="Node">{{ detail.sourceNode || "-" }}</el-descriptions-item>
      <el-descriptions-item label="Profile">{{ detail.profileName || "-" }}</el-descriptions-item>
      <el-descriptions-item label="Title" :span="2">{{ detail.title }}</el-descriptions-item>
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
        <el-table :data="detail.logs" empty-text="No logs available.">
          <el-table-column prop="timestamp" label="Timestamp" width="220" />
          <el-table-column prop="level" label="Level" width="120" />
          <el-table-column prop="message" label="Message" />
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="Checkpoints">
        <el-table :data="detail.checkpoints" empty-text="No checkpoints available.">
          <el-table-column prop="checkpointId" label="Checkpoint ID" width="180" />
          <el-table-column prop="createdAt" label="Created At" width="220" />
          <el-table-column prop="summary" label="Summary" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useRoute } from "vue-router";
import { fetchRunDetail, type RunDetail } from "../services/runs";

const route = useRoute();
const detail = ref<RunDetail>({
  id: Number(route.params.runId || 0),
  externalRunId: "",
  title: "Loading run...",
  status: "UNKNOWN",
  blockerReason: null,
  sourceNode: null,
  profileName: null,
  syncedAt: "",
  timeline: [],
  logs: [],
  checkpoints: []
});

onMounted(async () => {
  const runId = String(route.params.runId || "1");
  detail.value = await fetchRunDetail(runId);
});
</script>
