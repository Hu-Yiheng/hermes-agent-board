<template>
  <section class="page-card">
    <h2>Board</h2>
    <p>Board now shows derived workflow items from real runs and review items.</p>

    <div class="kanban-grid">
      <el-card v-for="column in columns" :key="column.key" shadow="hover">
        <h3>{{ column.title }} <small>({{ column.items.length }})</small></h3>
        <div v-if="column.items.length" class="board-item-list">
          <div v-for="item in column.items" :key="item.id" class="board-item">
            <strong>{{ item.title }}</strong>
            <p>{{ item.nodeName || "-" }} · {{ item.profileName || "-" }}</p>
            <p>{{ item.recommendedAction || "-" }}</p>
            <div class="board-item-actions">
              <el-select
                size="small"
                :model-value="item.status"
                style="width: 150px"
                @change="(value: string | number | boolean) => changeStatus(item.id, String(value))"
              >
                <el-option label="Inbox" value="inbox" />
                <el-option label="Running" value="running" />
                <el-option label="Blocked" value="blocked" />
                <el-option label="Needs Review" value="needs_review" />
                <el-option label="Promote" value="promote" />
                <el-option label="Done" value="done" />
              </el-select>
            </div>
          </div>
        </div>
        <p v-else>No work items yet.</p>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { fetchBoard, updateWorkItem, type BoardColumn } from "../services/board";

const columns = ref<BoardColumn[]>([]);

const loadBoard = async () => {
  columns.value = (await fetchBoard()).columns;
};

const changeStatus = async (workItemId: number, status: string) => {
  await updateWorkItem(workItemId, { status });
  ElMessage.success("Work item updated");
  await loadBoard();
};

onMounted(loadBoard);
</script>
