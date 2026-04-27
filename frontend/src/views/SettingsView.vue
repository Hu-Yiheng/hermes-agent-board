<template>
  <section class="page-card settings-page">
    <h2>Settings</h2>
    <p>Admin settings cover user roles and the spend budget that drives Overview alerts.</p>

    <el-card shadow="hover" header="Spend budget" style="margin-top: 20px">
      <p class="settings-helper">
        Leave a field blank to disable that bucket. Alerts on Overview light up at the configured percentage thresholds.
      </p>
      <el-form label-position="top" :model="budgetForm" class="budget-form">
        <el-form-item label="Daily limit (USD)">
          <el-input-number v-model="budgetForm.dailyLimitUsd" :min="0" :precision="2" :step="0.5" :controls="false" placeholder="e.g. 5" style="width: 200px" />
        </el-form-item>
        <el-form-item label="Weekly limit (USD)">
          <el-input-number v-model="budgetForm.weeklyLimitUsd" :min="0" :precision="2" :step="1" :controls="false" placeholder="e.g. 25" style="width: 200px" />
        </el-form-item>
        <el-form-item label="Monthly limit (USD)">
          <el-input-number v-model="budgetForm.monthlyLimitUsd" :min="0" :precision="2" :step="5" :controls="false" placeholder="e.g. 100" style="width: 200px" />
        </el-form-item>
        <el-form-item label="Alert thresholds (%)">
          <el-input v-model="budgetForm.thresholds" placeholder="50,80,95" style="width: 240px" />
        </el-form-item>
      </el-form>
      <div class="settings-actions">
        <el-button type="primary" :loading="savingBudget" @click="saveBudget">Save budget</el-button>
        <span v-if="budget" class="settings-helper">
          Current spend — daily ${{ Number(budget.dailySpendUsd ?? 0).toFixed(2) }}
          · weekly ${{ Number(budget.weeklySpendUsd ?? 0).toFixed(2) }}
          · monthly ${{ Number(budget.monthlySpendUsd ?? 0).toFixed(2) }}
          (severity {{ budget.severity }})
        </span>
      </div>
    </el-card>

    <el-card shadow="hover" header="Users &amp; roles" style="margin-top: 20px">
      <el-table :data="rows" stripe size="small">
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
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import { fetchUsers, updateUserRole, type UserAccount } from "../services/users";
import { fetchBudget, updateBudget, type BudgetSummary } from "../services/budget";

const rows = ref<UserAccount[]>([]);
const budget = ref<BudgetSummary | null>(null);
const savingBudget = ref(false);
const budgetForm = reactive({
  dailyLimitUsd: undefined as number | undefined,
  weeklyLimitUsd: undefined as number | undefined,
  monthlyLimitUsd: undefined as number | undefined,
  thresholds: "50,80,95"
});

const loadUsers = async () => {
  rows.value = await fetchUsers();
};

const loadBudget = async () => {
  const data = await fetchBudget();
  budget.value = data;
  budgetForm.dailyLimitUsd = data.dailyLimitUsd ?? undefined;
  budgetForm.weeklyLimitUsd = data.weeklyLimitUsd ?? undefined;
  budgetForm.monthlyLimitUsd = data.monthlyLimitUsd ?? undefined;
  budgetForm.thresholds = (data.alertThresholds || [50, 80, 95]).join(",");
};

const changeRole = async (userId: number, role: string) => {
  await updateUserRole(userId, role as UserAccount["role"]);
  ElMessage.success("User role updated");
  await loadUsers();
};

const saveBudget = async () => {
  savingBudget.value = true;
  try {
    const thresholds = budgetForm.thresholds
      .split(",")
      .map((s) => Number(s.trim()))
      .filter((n) => Number.isFinite(n) && n >= 0 && n <= 100);
    budget.value = await updateBudget({
      dailyLimitUsd: budgetForm.dailyLimitUsd ?? null,
      weeklyLimitUsd: budgetForm.weeklyLimitUsd ?? null,
      monthlyLimitUsd: budgetForm.monthlyLimitUsd ?? null,
      alertThresholds: thresholds.length ? thresholds : [50, 80, 95]
    });
    ElMessage.success("Budget updated");
  } catch (error: any) {
    ElMessage.error(`Failed to save: ${error?.message || "unknown error"}`);
  } finally {
    savingBudget.value = false;
  }
};

onMounted(async () => {
  await Promise.all([loadUsers(), loadBudget()]);
});
</script>

<style scoped>
.settings-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.settings-helper {
  color: #64748b;
  font-size: 12px;
  margin: 0 0 8px;
}

.budget-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(200px, 1fr));
  gap: 4px 24px;
}

.settings-actions {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-top: 8px;
}
</style>
