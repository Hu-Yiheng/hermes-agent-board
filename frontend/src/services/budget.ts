import { http } from "./http";

export type BudgetSeverity = "ok" | "notice" | "warning" | "critical";

export type BudgetSummary = {
  dailyLimitUsd: number | null;
  weeklyLimitUsd: number | null;
  monthlyLimitUsd: number | null;
  dailySpendUsd: number;
  weeklySpendUsd: number;
  monthlySpendUsd: number;
  dailyUtilization: number | null;
  weeklyUtilization: number | null;
  monthlyUtilization: number | null;
  alertThresholds: number[];
  severity: BudgetSeverity;
};

export type BudgetUpdate = {
  dailyLimitUsd?: number | null;
  weeklyLimitUsd?: number | null;
  monthlyLimitUsd?: number | null;
  alertThresholds?: number[];
};

export const fetchBudget = async () => {
  const { data } = await http.get<BudgetSummary>("/settings/budget");
  return data;
};

export const updateBudget = async (payload: BudgetUpdate) => {
  const { data } = await http.put<BudgetSummary>("/settings/budget", payload);
  return data;
};
