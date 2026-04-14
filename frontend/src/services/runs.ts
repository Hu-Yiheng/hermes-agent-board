import { http } from "./http";

export type RunSummary = {
  id: number;
  externalRunId: string;
  nodeId: number | null;
  nodeName: string | null;
  profileId: number | null;
  profileName: string | null;
  title: string;
  status: string;
  blockerReason: string | null;
  startedAt: string | null;
  finishedAt: string | null;
  updatedAt: string | null;
};

export type RunDetail = {
  id: number;
  externalRunId: string;
  title: string;
  status: string;
  blockerReason: string | null;
  sourceNode: string | null;
  profileName: string | null;
  syncedAt: string;
  timeline: Array<{
    timestamp: string | null;
    category: string;
    message: string;
  }>;
  logs: Array<{
    timestamp: string | null;
    level: string;
    message: string;
  }>;
  checkpoints: Array<{
    checkpointId: string;
    createdAt: string | null;
    summary: string;
  }>;
};

export type RunListPayload = {
  items: RunSummary[];
  totalElements: number;
  page: number;
  size: number;
};

export type RunQuery = {
  nodeId?: number;
  profileId?: number;
  status?: string;
  keyword?: string;
  page?: number;
  size?: number;
};

export const fetchRuns = async (params: RunQuery = {}) => {
  const { data } = await http.get<RunListPayload>("/runs", { params });
  return data;
};

export const fetchRunDetail = async (runId: string | number) => {
  const { data } = await http.get<RunDetail>(`/runs/${runId}`);
  return data;
};
