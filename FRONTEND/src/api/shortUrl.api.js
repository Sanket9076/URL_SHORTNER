import axiosInstance, { API_URL } from "../utils/axiosInstance";

export const createShortUrl = async (url, slug, options = {}) => {
  const payload = { url: url.trim() };
  if (slug && slug.trim()) {
    payload.slug = slug.trim();
  }
  if (options.expiresAt) {
    payload.expiresAt = new Date(options.expiresAt).toISOString();
  }
  if (options.maxClicks !== undefined && options.maxClicks !== "") {
    payload.maxClicks = Number(options.maxClicks);
  }
  if (options.password && options.password.trim()) {
    payload.password = options.password;
  }
  const { data } = await axiosInstance.post("/api/create", payload);
  return data;
};

export const updateShortUrlDestination = async (id, url) => {
  const { data } = await axiosInstance.patch(`/api/urls/${id}`, { url: url.trim() });
  return data;
};

export const updateRoutingRules = async (id, rules) => {
  const { data } = await axiosInstance.put(`/api/urls/${id}/rules`, { rules });
  return data;
};

export const getQrDownloadUrl = (id) => `${API_URL}/api/urls/${id}/qr`;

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
