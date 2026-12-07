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

export const getUrlAnalytics = async (id, { days = 30, from, to } = {}) => {
  const params = {};
  if (from && to) {
    params.from = new Date(from).toISOString();
    params.to = new Date(`${to}T23:59:59.999Z`).toISOString();
  } else {
    params.days = days;
  }
  const { data } = await axiosInstance.get(`/api/urls/${id}/analytics`, { params });
  return data;
};
