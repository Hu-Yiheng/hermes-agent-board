<template>
  <section class="page-card">
    <h2>Review</h2>
    <p>Review queue API is connected. We can now layer real review DTOs on top.</p>

    <el-table :data="rows" empty-text="No review items yet." stripe>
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
import { fetchReviewItems } from "../services/review";

const rows = ref<object[]>([]);

onMounted(async () => {
  rows.value = await fetchReviewItems();
});
</script>
