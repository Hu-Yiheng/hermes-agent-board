import { http } from "./http";

export type RunScore = {
  id: number;
  runId: number;
  scorer: string;
  metric: string;
  score: number;
  comment: string | null;
  externalEvalRunId: string | null;
  createdAt: string;
};

export const fetchRunScores = async (runId: number) => {
  const { data } = await http.get<RunScore[]>(`/runs/${runId}/scores`);
  return data;
};

export const submitRunScore = async (
  runId: number,
  payload: { score: number; metric?: string; comment?: string }
) => {
  const { data } = await http.post<RunScore>(`/runs/${runId}/score`, payload);
  return data;
};

export const evaluateRun = async (runId: number, metric: string) => {
  const { data } = await http.post<RunScore>(`/runs/${runId}/evaluate`, null, { params: { metric } });
  return data;
};

export const fetchSupportedMetrics = async (runId: number) => {
  const { data } = await http.get<{ supported: string[] }>(`/runs/${runId}/score/metrics`);
  return data.supported;
};
