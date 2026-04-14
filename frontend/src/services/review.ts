import { http } from "./http";

export type ReviewItem = {
  id: number;
  reviewType: string;
  status: string;
  title: string | null;
  summary: string | null;
  linkedRunId: number | null;
  linkedMemoryId: number | null;
  createdAt: string | null;
  resolvedAt: string | null;
};

export const fetchReviewItems = async () => {
  const { data } = await http.get<ReviewItem[]>("/review");
  return data;
};

export const approveReviewItem = async (reviewItemId: number) => {
  const { data } = await http.post<ReviewItem>(`/review/${reviewItemId}/approve`);
  return data;
};

export const rejectReviewItem = async (reviewItemId: number) => {
  const { data } = await http.post<ReviewItem>(`/review/${reviewItemId}/reject`);
  return data;
};
