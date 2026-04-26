import { http } from "./http";

export type NodeProfile = {
  id: number;
  profileKey: string;
  displayName: string;
  status: string;
};

export type NodeItem = {
  id: number;
  name: string;
  description: string | null;
  baseUrl: string;
  enabled: boolean;
  status: string;
  lastError: string | null;
  lastPingAt: string | null;
  lastSyncedAt: string | null;
  connectorType: string;
  connectorConfig: string | null;
  maskedAccessToken: string;
  profiles: NodeProfile[];
};

export type SaveNodePayload = {
  name: string;
  description: string;
  baseUrl: string;
  accessToken: string;
  enabled: boolean;
  connectorType: string;
  connectorConfig: string;
};

export type NodePingResult = {
  nodeId: number;
  online: boolean;
  message: string;
};

export type NodeSyncProfilesResult = {
  nodeId: number;
  syncedProfiles: number;
  profiles: NodeProfile[];
};

export const fetchNodes = async () => {
  const { data } = await http.get<NodeItem[]>("/nodes");
  return data;
};

export const fetchNodeDetail = async (nodeId: number) => {
  const { data } = await http.get<NodeItem>(`/nodes/${nodeId}`);
  return data;
};

export const createNode = async (payload: SaveNodePayload) => {
  const { data } = await http.post<NodeItem>("/nodes", payload);
  return data;
};

export const updateNode = async (nodeId: number, payload: SaveNodePayload) => {
  const { data } = await http.put<NodeItem>(`/nodes/${nodeId}`, payload);
  return data;
};

export const pingNode = async (nodeId: number) => {
  const { data } = await http.post<NodePingResult>(`/nodes/${nodeId}/ping`);
  return data;
};

export const syncNodeProfiles = async (nodeId: number) => {
  const { data } = await http.post<NodeSyncProfilesResult>(`/nodes/${nodeId}/sync-profiles`);
  return data;
};
