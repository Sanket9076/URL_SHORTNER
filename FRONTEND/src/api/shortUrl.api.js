import axiosInstance from "../utils/axiosInstance";

export const createShortUrl = async (url, slug) => {
  const payload = slug && slug.trim() ? { url: url.trim(), slug: slug.trim() } : { url: url.trim() };
  const { data } = await axiosInstance.post("/api/create", payload);
  return data;
};

export const deleteShortUrl = async (id) => {
  const { data } = await axiosInstance.delete(`/api/urls/${id}`);
  return data;
};
