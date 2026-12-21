import { create } from 'zustand';
import { api, getGuestSessionToken } from '@/lib/api';

export interface AuthUser {
  id: number;
  fullName: string;
  email: string;
  phone?: string;
  role: 'ADMIN' | 'STAFF' | 'CUSTOMER' | 'WHOLESALE_CUSTOMER';
  preferredLang?: string;
  wholesaleStatus?: string;
  wholesaleDiscountPercent?: number;
  businessName?: string;
  isDemo?: boolean;
}

interface AuthState {
  user: AuthUser | null;
  accessToken: string | null;
  setSession: (accessToken: string, refreshToken: string, user: AuthUser) => Promise<void>;
  refreshUser: () => Promise<void>;
  logout: () => Promise<void>;
}

const storedUser = (() => {
  try {
    const raw = localStorage.getItem('pj_user');
    return raw ? (JSON.parse(raw) as AuthUser) : null;
  } catch {
    return null;
  }
})();

export const useAuthStore = create<AuthState>((set) => ({
  user: storedUser,
  accessToken: localStorage.getItem('pj_access_token'),

  setSession: async (accessToken, refreshToken, user) => {
    localStorage.setItem('pj_access_token', accessToken);
    localStorage.setItem('pj_refresh_token', refreshToken);
    localStorage.setItem('pj_user', JSON.stringify(user));
    set({ accessToken, user });
    // Merge guest cart into authenticated user's cart
    const guest = localStorage.getItem('pj_guest_cart');
    if (guest) {
      try {
        await api.post(`/cart/merge/${guest}`);
      } catch {
        // Ignore if no guest cart exists
      }
    }
  },

  refreshUser: async () => {
    const token = localStorage.getItem('pj_access_token');
    if (!token) return;
    try {
      const { data } = await api.get<AuthUser>('/account/me');
      localStorage.setItem('pj_user', JSON.stringify(data));
      set({ user: data });
    } catch {
      // Handled by interceptor
    }
  },

  logout: async () => {
    const refreshToken = localStorage.getItem('pj_refresh_token');
    try {
      if (refreshToken) await api.post('/auth/logout', { refreshToken });
    } catch {
      // Best-effort revoke
    }
    localStorage.removeItem('pj_access_token');
    localStorage.removeItem('pj_refresh_token');
    localStorage.removeItem('pj_user');
    getGuestSessionToken();
    set({ user: null, accessToken: null });
  },
}));
