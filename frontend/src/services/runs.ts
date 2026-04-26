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
  sourcePlatform: string | null;
  model: string | null;
  provider: string | null;
  durationMs: number | null;
  toolCallCount: number | null;
  childRunCount: number | null;
  estimatedCostUsd: number | null;
  failureStage: string | null;
  rootCauseCategory: string | null;
  hasCheckpoint: boolean;
  needsReview: boolean;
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
  sourcePlatform: string | null;
  model: string | null;
  provider: string | null;
  durationMs: number | null;
  toolCallCount: number | null;
  childRunCount: number | null;
  estimatedCostUsd: number | null;
  failureStage: string | null;
  rootCauseCategory: string | null;
  hasCheckpoint: boolean;
  needsReview: boolean;
  startedAt: string | null;
  finishedAt: string | null;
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
  needsReview?: boolean;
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

export const rollbackCheckpoint = async (runId: number, checkpointId: string) => {
  await http.post(`/runs/${runId}/checkpoints/${encodeURIComponent(checkpointId)}/rollback`);
};

export type PromoteRunPayload = {
  name?: string;
  schedule?: string;
  prompt?: string;
  deliver?: string;
};

export type PromoteRunResult = {
  automationId: number;
  externalJobId: string;
  name: string;
  schedule: string;
};

export const promoteRun = async (runId: number, payload: PromoteRunPayload = {}) => {
  const { data } = await http.post<PromoteRunResult>(`/runs/${runId}/promote`, payload);
  return data;
};
