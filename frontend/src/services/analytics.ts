import { http } from "./http";

export type AnalyticsPayload = {
  costTrend: unknown[];
  successTrend: unknown[];
  topProfiles: unknown[];
};

export const fetchAnalytics = async () => {
  const { data } = await http.get<AnalyticsPayload>("/analytics");
  return data;
};
