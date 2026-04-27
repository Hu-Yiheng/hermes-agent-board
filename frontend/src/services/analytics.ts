import { http } from "./http";

export type AnalyticsSummary = {
  runCount: number;
  succeededRuns: number;
  failedRuns: number;
  successRate: number;
  humanTakeoverRate: number;
  totalCostUsd: number;
  costPerSuccessUsd: number | null;
};

export type AnalyticsDailyPoint = {
  date: string;
  runCount: number;
  successRate: number;
  costUsd: number;
};

export type AnalyticsProfileBreakdown = {
  profileId: number;
  profileName: string;
  runCount: number;
  successRate: number;
  humanTakeoverRate: number;
  costUsd: number;
};

export type AnalyticsErrorCategory = {
  category: string;
  count: number;
};

export type AnalyticsPayload = {
  summary: AnalyticsSummary;
  daily: AnalyticsDailyPoint[];
  profiles: AnalyticsProfileBreakdown[];
  errorCategories: AnalyticsErrorCategory[];
  generatedAt: string;
};

export type AnalyticsQuery = {
  profileId?: number;
  days?: number;
};

export const fetchAnalytics = async (params: AnalyticsQuery = {}) => {
  const { data } = await http.get<AnalyticsPayload>("/analytics", { params });
  return data;
};

export type ToolStat = {
  tool: string;
  totalCalls: number;
  failureCount: number;
  successRate: number;
  avgDurationMs: number;
  errorSamples: string[];
};

export const fetchToolStats = async () => {
  const { data } = await http.get<ToolStat[]>("/analytics/tools");
  return data;
};
