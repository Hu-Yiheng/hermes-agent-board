import { http } from "./http";

export type AutomationItem = {
  id: number;
  profileId: number | null;
  profileName: string | null;
  externalJobId: string;
  name: string;
  schedule: string;
  state: string;
  prompt: string | null;
  deliver: string | null;
  lastRunAt: string | null;
  nextRunAt: string | null;
  successRate30d: number | null;
  avgDurationMs: number | null;
  avgCostUsd: number | null;
  selfContainedScore: number | null;
  deliveryHealth: number | null;
  overlapRisk: number | null;
  updatedAt: string | null;
};

export type CreateAutomationPayload = {
  profileId: number;
  name: string;
  schedule: string;
  prompt?: string;
  deliver?: string;
};

export const fetchAutomations = async (profileId?: number) => {
  const { data } = await http.get<AutomationItem[]>("/automations", { params: profileId ? { profileId } : undefined });
  return data;
};

export const createAutomation = async (payload: CreateAutomationPayload) => {
  const { data } = await http.post<AutomationItem>("/automations", payload);
  return data;
};

export const triggerAutomation = async (automationId: number) => {
  const { data } = await http.post<AutomationItem>(`/automations/${automationId}/trigger`);
  return data;
};

export const pauseAutomation = async (automationId: number) => {
  const { data } = await http.post<AutomationItem>(`/automations/${automationId}/pause`);
  return data;
};

export const resumeAutomation = async (automationId: number) => {
  const { data } = await http.post<AutomationItem>(`/automations/${automationId}/resume`);
  return data;
};

export const deleteAutomation = async (automationId: number) => {
  await http.delete(`/automations/${automationId}`);
};
