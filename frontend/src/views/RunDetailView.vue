<template>
  <section class="page-card">
    <h2>Run Detail</h2>
    <p>Each run detail now resolves through the backend route parameter API.</p>

    <el-descriptions :column="2" border>
      <el-descriptions-item label="Run ID">{{ detail.id }}</el-descriptions-item>
      <el-descriptions-item label="Status">{{ detail.status }}</el-descriptions-item>
      <el-descriptions-item label="Title" :span="2">{{ detail.title }}</el-descriptions-item>
    </el-descriptions>

    <el-timeline style="margin-top: 24px">
      <el-timeline-item v-for="item in detail.timeline" :key="item">
        {{ item }}
      </el-timeline-item>
    </el-timeline>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useRoute } from "vue-router";
import { fetchRunDetail, type RunDetail } from "../services/runs";

const route = useRoute();
const detail = ref<RunDetail>({
  id: Number(route.params.runId || 0),
  title: "Loading run...",
  status: "UNKNOWN",
  timeline: []
});

onMounted(async () => {
  const runId = String(route.params.runId || "1");
  detail.value = await fetchRunDetail(runId);
});
</script>
