import { http } from "./http";

export type RunSummary = {
  id: number;
  title: string;
  status: string;
  blockerReason: string | null;
};

export type RunDetail = {
  id: number;
  title: string;
  status: string;
  timeline: string[];
};

export const fetchRuns = async () => {
  const { data } = await http.get<RunSummary[]>("/runs");
  return data;
};

export const fetchRunDetail = async (runId: string | number) => {
  const { data } = await http.get<RunDetail>(`/runs/${runId}`);
  return data;
};
