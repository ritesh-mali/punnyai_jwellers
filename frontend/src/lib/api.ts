import axios from 'axios';

const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api/v1';

export const api = axios.create({
  baseURL: API_BASE,
  headers: { 'Content-Type': 'application/json' },
});

export function getGuestSessionToken(): string {
  let t = localStorage.getItem('pj_guest_cart');
  if (!t) {
    t = 'guest_' + Math.random().toString(36).slice(2) + Date.now().toString(36);
    localStorage.setItem('pj_guest_cart', t);
  }
  return t;
}

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('pj_access_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (r) => r,
  async (err) => {
    const orig = err.config;
    if (err.response?.status === 401 && !orig._retry && localStorage.getItem('pj_refresh_token')) {
      orig._retry = true;
      try {
        const { data } = await axios.post(`${API_BASE}/auth/refresh`, {
          refreshToken: localStorage.getItem('pj_refresh_token'),
        });
        localStorage.setItem('pj_access_token', data.accessToken);
        localStorage.setItem('pj_refresh_token', data.refreshToken);
        orig.headers.Authorization = `Bearer ${data.accessToken}`;
        return api(orig);
      } catch {
        localStorage.removeItem('pj_access_token');
        localStorage.removeItem('pj_refresh_token');
        localStorage.removeItem('pj_user');
      }
    }
    return Promise.reject(err);
  }
);

export function apiErrorMessage(err: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (axios.isAxiosError(err)) {
    const d = err.response?.data as { message?: string; fieldErrors?: Record<string, string> } | undefined;
    if (d?.fieldErrors) {
      const first = Object.values(d.fieldErrors)[0];
      if (first) return first;
    }
    return d?.message || fallback;
  }
  return fallback;
}
