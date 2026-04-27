import { http } from "./http";
import type { BudgetSummary } from "./budget";

export type ProfileHealthEntry = {
  profileId: number;
  profileName: string;
  nodeName: string | null;
  status: string;
  runCount: number;
  successRate: number;
  blockedRuns: number;
  costUsd: number;
};

export type RecentIncident = {
  runId: number;
  title: string;
  status: string;
  profileName: string | null;
  blockerReason: string | null;
  rootCauseCategory: string | null;
  updatedAt: string | null;
};

export type PromoteCandidate = {
  runId: number;
  title: string;
  profileName: string | null;
  toolCallCount: number | null;
  estimatedCostUsd: number | null;
};

export type LiveTickerEntry = {
  runId: number;
  title: string;
  profileName: string | null;
  startedAt: string | null;
  model: string | null;
};

export type TrendPoint = {
  date: string;
  value: number;
};

export type OverviewPayload = {
  gatewayStatus: string;
  runningRuns: number;
  blockedRuns: number;
  pendingReviews: number;
  successRate7d: number;
  humanTakeoverRate7d: number;
  cost7dUsd: number;
  costPerSuccess7d: number | null;
  topErrorCategory: string | null;
  topReusedSkill: string | null;
  memoryConflicts: number;
  profileHealth: ProfileHealthEntry[];
  recentIncidents: RecentIncident[];
  promoteCandidates: PromoteCandidate[];
  liveTicker: LiveTickerEntry[];
  costTrend: TrendPoint[];
  successTrend: TrendPoint[];
  generatedAt: string;
  budget: BudgetSummary | Record<string, never>;
};

export type OverviewQuery = {
  profileId?: number;
  days?: number;
};

export const fetchOverview = async (params: OverviewQuery = {}) => {
  const { data } = await http.get<OverviewPayload>("/overview", { params });
  return data;
};
