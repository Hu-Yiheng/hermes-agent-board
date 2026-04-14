<template>
  <section class="page-card">
    <h2>Review</h2>
    <p>Review queue now contains platform-generated items for failed runs and promotion candidates.</p>

    <el-table :data="rows" empty-text="No review items yet." stripe>
      <el-table-column prop="reviewType" label="Type" width="180" />
      <el-table-column prop="title" label="Title" min-width="220" />
      <el-table-column prop="summary" label="Summary" min-width="220" />
      <el-table-column prop="status" label="Status" width="140" />
      <el-table-column label="Actions" width="200">
        <template #default="{ row }">
          <el-button text type="success" @click="approve(row.id)">Approve</el-button>
          <el-button text type="danger" @click="reject(row.id)">Reject</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { approveReviewItem, fetchReviewItems, rejectReviewItem, type ReviewItem } from "../services/review";

const rows = ref<ReviewItem[]>([]);

const loadReview = async () => {
  rows.value = await fetchReviewItems();
};

const approve = async (reviewItemId: number) => {
  await approveReviewItem(reviewItemId);
  ElMessage.success("Review approved");
  await loadReview();
};

const reject = async (reviewItemId: number) => {
  await rejectReviewItem(reviewItemId);
  ElMessage.success("Review rejected");
  await loadReview();
};

onMounted(loadReview);
</script>
