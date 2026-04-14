import { http } from "./http";

export type BoardPayload = {
  columns: string[];
};

export const fetchBoard = async () => {
  const { data } = await http.get<BoardPayload>("/board");
  return data;
};
