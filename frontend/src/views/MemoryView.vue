<template>
  <section class="page-card">
    <h2>Memory</h2>
    <p>Memory list API is connected and ready for real records.</p>

    <el-table :data="rows" empty-text="No memory entries yet." stripe>
      <el-table-column label="Payload Preview">
        <template #default="{ row }">
          <code>{{ JSON.stringify(row) }}</code>
        </template>
      </el-table-column>
    </el-table>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { fetchMemoryEntries } from "../services/memory";

const rows = ref<object[]>([]);

onMounted(async () => {
  rows.value = await fetchMemoryEntries();
});
</script>
