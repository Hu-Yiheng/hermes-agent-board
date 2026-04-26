<template>
  <section class="page-card">
    <h2>Settings</h2>
    <p>Admin settings now provide baseline user and role management.</p>

    <el-table :data="rows" stripe>
      <el-table-column prop="username" label="Username" min-width="180" />
      <el-table-column label="Role" min-width="220">
        <template #default="{ row }">
          <el-select :model-value="row.role" style="width: 180px" @change="(value: string | number | boolean) => changeRole(row.id, String(value))">
            <el-option label="Admin" value="ADMIN" />
            <el-option label="Operator" value="OPERATOR" />
            <el-option label="Reviewer" value="REVIEWER" />
          </el-select>
        </template>
      </el-table-column>
    </el-table>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { fetchUsers, updateUserRole, type UserAccount } from "../services/users";

const rows = ref<UserAccount[]>([]);

const loadUsers = async () => {
  rows.value = await fetchUsers();
};

const changeRole = async (userId: number, role: string) => {
  await updateUserRole(userId, role as UserAccount["role"]);
  ElMessage.success("User role updated");
  await loadUsers();
};

onMounted(loadUsers);
</script>
