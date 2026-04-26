import { http } from "./http";

export type SkillItem = {
  id: number;
  profileId: number | null;
  profileName: string | null;
  externalSkillId: string;
  name: string;
  category: string;
  description: string | null;
  sourceType: string;
  enabled: boolean;
  version: number;
  useCount7d: number;
  useCount30d: number;
  successRate30d: number | null;
  avgDurationSavedSec: number | null;
  avgCostSavedUsd: number | null;
  lastUsedAt: string | null;
  updatedAt: string | null;
};

export type SkillVersion = {
  version: number;
  updatedAt: string | null;
  summary: string | null;
};

export const fetchSkills = async (profileId?: number) => {
  const { data } = await http.get<SkillItem[]>("/skills", { params: profileId ? { profileId } : undefined });
  return data;
};

export const toggleSkill = async (skillId: number) => {
  const { data } = await http.post<SkillItem>(`/skills/${skillId}/toggle`);
  return data;
};

export const fetchSkillVersions = async (skillId: number) => {
  const { data } = await http.get<SkillVersion[]>(`/skills/${skillId}/versions`);
  return data;
};
