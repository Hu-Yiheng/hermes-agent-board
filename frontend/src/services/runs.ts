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

export type RunChild = {
  id: number;
  externalRunId: string;
  title: string;
  status: string;
  model: string | null;
  durationMs: number | null;
  estimatedCostUsd: number | null;
  startedAt: string | null;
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
  parentExternalRunId: string | null;
  parentRunId: number | null;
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
  childRuns: RunChild[];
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

export const fetchRunDetail = async (runId: string | number, refresh = false) => {
  const { data } = await http.get<RunDetail>(`/runs/${runId}`, refresh ? { params: { refresh: true } } : undefined);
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

export type StartRunPayload = {
  profileId: number;
  input: string;
  instructions?: string;
};

export type StartRunResult = {
  nodeId: number;
  externalRunId: string;
  status: string;
};

export const startRun = async (payload: StartRunPayload) => {
  const { data } = await http.post<StartRunResult>("/runs/start", payload);
  return data;
};

export type RunStreamEvent = {
  event: string;
  run_id?: string;
  delta?: string;
  text?: string;
  output?: string;
  usage?: Record<string, number>;
  timestamp?: number;
  [key: string]: unknown;
};

export type RunStreamHandle = {
  abort: () => void;
};

export const openRunStream = (
  nodeId: number,
  externalRunId: string,
  accessToken: string,
  handlers: {
    onEvent: (event: RunStreamEvent) => void;
    onError?: (error: unknown) => void;
    onClose?: () => void;
  }
): RunStreamHandle => {
  const controller = new AbortController();
  const baseURL = import.meta.env.VITE_API_BASE_URL || "/api";
  const url = `${baseURL}/runs/stream/${nodeId}/${encodeURIComponent(externalRunId)}`;

  (async () => {
    try {
      const response = await fetch(url, {
        method: "GET",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          Accept: "text/event-stream"
        },
        signal: controller.signal,
        credentials: "include"
      });
      if (!response.ok || !response.body) {
        throw new Error(`Stream HTTP ${response.status}`);
      }
      const reader = response.body.getReader();
      const decoder = new TextDecoder("utf-8");
      let buffer = "";
      while (true) {
        const { value, done } = await reader.read();
        if (done) {
          break;
        }
        buffer += decoder.decode(value, { stream: true });
        let idx;
        while ((idx = buffer.indexOf("\n\n")) >= 0) {
          const block = buffer.slice(0, idx);
          buffer = buffer.slice(idx + 2);
          for (const line of block.split("\n")) {
            if (line.startsWith("data:")) {
              const payload = line.slice(5).trim();
              if (!payload) continue;
              try {
                handlers.onEvent(JSON.parse(payload) as RunStreamEvent);
              } catch {
                handlers.onEvent({ event: "raw", text: payload });
              }
            }
          }
        }
      }
      handlers.onClose?.();
    } catch (error) {
      if ((error as Error).name === "AbortError") {
        handlers.onClose?.();
      } else {
        handlers.onError?.(error);
      }
    }
  })();

  return { abort: () => controller.abort() };
};
