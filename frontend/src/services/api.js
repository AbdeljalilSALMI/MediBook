import axios from "axios";
export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || "http://localhost:8080/api",
  timeout: 12000,
});
let token = null;
let onUnauthorized = null;
export function setToken(value) {
  token = value;
}
export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}
api.interceptors.request.use((config) => {
  if (token) config.headers.Authorization = "Bearer " + token;
  return config;
});
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 && !error.config?.url?.startsWith("/auth/login")) {
      if (onUnauthorized) onUnauthorized();
    }
    return Promise.reject(error);
  },
);
export const problem = (e) =>
  e.response?.data?.message || "Service indisponible. Veuillez réessayer.";
