import { http } from "./http";

export type WorkItem = {
  id: number;
  itemType: string;
  title: string;
  status: string;
  priority: string;
  owner: string | null;
  nodeName: string | null;
  profileName: string | null;
  recommendedAction: string | null;
  linkedRunId: number | null;
  linkedReviewId: number | null;
};

export type BoardColumn = {
  key: string;
  title: string;
  items: WorkItem[];
};

export type BoardPayload = {
  columns: BoardColumn[];
};

export const fetchBoard = async () => {
  const { data } = await http.get<BoardPayload>("/board");
  return data;
};

export const updateWorkItem = async (workItemId: number, payload: { status?: string; owner?: string; priority?: string }) => {
  const { data } = await http.patch<WorkItem>(`/board/work-items/${workItemId}`, payload);
  return data;
};
