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
            <p>Owner: {{ item.owner || "-" }}</p>
            <p>Priority: {{ item.priority || "-" }}</p>
            <div class="board-item-actions">
              <template v-if="authStore.canEditBoard">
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
                <el-input
                  size="small"
                  :model-value="item.owner || ''"
                  placeholder="Owner"
                  style="width: 150px"
                  @change="(value: string) => changeOwner(item.id, value)"
                />
                <el-select
                  size="small"
                  :model-value="item.priority"
                  style="width: 150px"
                  @change="(value: string | number | boolean) => changePriority(item.id, String(value))"
                >
                  <el-option label="Low" value="LOW" />
                  <el-option label="Medium" value="MEDIUM" />
                  <el-option label="High" value="HIGH" />
                  <el-option label="Urgent" value="URGENT" />
                </el-select>
              </template>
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
import { useAuthStore } from "../stores/auth";

const columns = ref<BoardColumn[]>([]);
const authStore = useAuthStore();

const loadBoard = async () => {
  columns.value = (await fetchBoard()).columns;
};

const updateItem = async (workItemId: number, payload: { status?: string; owner?: string; priority?: string }, message: string) => {
  await updateWorkItem(workItemId, payload);
  ElMessage.success(message);
  await loadBoard();
};

const changeStatus = async (workItemId: number, status: string) => {
  await updateItem(workItemId, { status }, "Work item status updated");
};

const changeOwner = async (workItemId: number, owner: string) => {
  await updateItem(workItemId, { owner }, "Work item owner updated");
};

const changePriority = async (workItemId: number, priority: string) => {
  await updateItem(workItemId, { priority }, "Work item priority updated");
};

onMounted(loadBoard);
</script>
