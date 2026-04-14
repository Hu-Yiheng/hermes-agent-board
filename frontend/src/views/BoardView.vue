<template>
  <section class="page-card">
    <h2>Board</h2>
    <p>Backend-provided workflow columns are already flowing into the shell.</p>

    <div class="kanban-grid">
      <el-card v-for="column in columns" :key="column" shadow="hover">
        <h3>{{ formatColumn(column) }}</h3>
        <p>No work items yet.</p>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { fetchBoard } from "../services/board";

const columns = ref<string[]>([]);

const formatColumn = (value: string) => value.replaceAll("_", " ");

onMounted(async () => {
  columns.value = (await fetchBoard()).columns;
});
</script>
