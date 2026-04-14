import { http } from "./http";

export type OverviewPayload = {
  runningRuns: number;
  blockedRuns: number;
  pendingReviews: number;
  successRate7d: number;
  cost7dUsd: number;
};

export const fetchOverview = async () => {
  const { data } = await http.get<OverviewPayload>("/overview");
  return data;
};
