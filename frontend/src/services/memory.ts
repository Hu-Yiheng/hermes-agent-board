import { http } from "./http";

export type MemoryEntry = {
  id: number;
  profileId: number | null;
  profileName: string | null;
  content: string;
  status: string;
  source: string;
  hitCount30d: number | null;
  usefulnessScore: number | null;
  lastHitAt: string | null;
  pinned: boolean;
  stale: boolean;
  updatedAt: string | null;
};

export const fetchMemoryEntries = async (status?: string) => {
  const { data } = await http.get<MemoryEntry[]>("/memory", { params: status ? { status } : undefined });
  return data;
};

export const updateMemoryEntry = async (memoryId: number, payload: { content?: string; status?: string; pinned?: boolean }) => {
  const { data } = await http.patch<MemoryEntry>(`/memory/${memoryId}`, payload);
  return data;
};

export const archiveMemoryEntry = async (memoryId: number) => {
  const { data } = await http.post<MemoryEntry>(`/memory/${memoryId}/archive`);
  return data;
};

export const pinMemoryEntry = async (memoryId: number) => {
  const { data } = await http.post<MemoryEntry>(`/memory/${memoryId}/pin`);
  return data;
};

export const unpinMemoryEntry = async (memoryId: number) => {
  const { data } = await http.post<MemoryEntry>(`/memory/${memoryId}/unpin`);
  return data;
};
