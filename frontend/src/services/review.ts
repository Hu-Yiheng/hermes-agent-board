import { http } from "./http";

export const fetchReviewItems = async () => {
  const { data } = await http.get<object[]>("/review");
  return data;
};
