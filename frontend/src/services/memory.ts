import { http } from "./http";

export const fetchMemoryEntries = async () => {
  const { data } = await http.get<object[]>("/memory");
  return data;
};
