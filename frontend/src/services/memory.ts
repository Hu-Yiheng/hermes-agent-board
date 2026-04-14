import { http } from "./http";

export type MemoryEntry = {
  id: number;
  profileId: number | null;
  profileName: string | null;
  content: string;
  status: string;
  source: string;
  updatedAt: string | null;
};

export const fetchMemoryEntries = async () => {
  const { data } = await http.get<MemoryEntry[]>("/memory");
  return data;
};

export const updateMemoryEntry = async (memoryId: number, payload: { content?: string; status?: string }) => {
  const { data } = await http.patch<MemoryEntry>(`/memory/${memoryId}`, payload);
  return data;
};

export const archiveMemoryEntry = async (memoryId: number) => {
  const { data } = await http.post<MemoryEntry>(`/memory/${memoryId}/archive`);
  return data;
};
