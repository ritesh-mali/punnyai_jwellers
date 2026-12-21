import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { api, apiErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';

export function LoginPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const { setSession } = useAuthStore();
  const { toast } = useUIStore();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    try {
      const { data } = await api.post('/auth/login', { email, password });
      await setSession(data.accessToken, data.refreshToken, data.user);
      toast(`Welcome back, ${data.user.fullName}!`, 'success');
      const next = params.get('next');
      if (next) navigate(next);
      else if (data.user.role === 'ADMIN' || data.user.role === 'STAFF') navigate('/admin');
      else navigate('/');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-[75vh] flex items-center justify-center px-4 py-16">
      <div className="w-full max-w-md card-luxury p-8 space-y-5">
        <div className="text-center">
          <span className="text-xs font-semibold uppercase tracking-[0.22em] text-maroon">PUNNYAI JEWELERS</span>
          <h1 className="mt-1 font-display text-4xl font-semibold text-emerald-deep">Sign In</h1>
        </div>
        <form onSubmit={submit} className="space-y-4">
          <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="Email address" className="input-luxury" />
          <input type="password" required value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Password" className="input-luxury" />
          <button type="submit" disabled={loading} className="btn-emerald w-full">{loading ? 'Signing in...' : 'Sign In'}</button>
        </form>
        <div className="flex items-center justify-between text-xs text-charcoal-muted">
          <Link to="/reset-password" className="hover:text-maroon">Forgot password?</Link>
          <Link to="/register" className="text-maroon font-semibold hover:underline">Create account →</Link>
        </div>
      </div>
    </div>
  );
}

export function RegisterPage() {
  const navigate = useNavigate();
  const { setSession } = useAuthStore();
  const { toast } = useUIStore();
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    try {
      const { data } = await api.post('/auth/register', { fullName, email, phone, password });
      await setSession(data.accessToken, data.refreshToken, data.user);
      toast('Account created! Welcome to PUNNYAI JEWELERS.', 'success');
      navigate('/');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-[75vh] flex items-center justify-center px-4 py-16">
      <div className="w-full max-w-md card-luxury p-8 space-y-5">
        <div className="text-center">
          <span className="text-xs font-semibold uppercase tracking-[0.22em] text-maroon">Join Us</span>
          <h1 className="mt-1 font-display text-4xl font-semibold text-emerald-deep">Create Account</h1>
        </div>
        <form onSubmit={submit} className="space-y-4">
          <input required value={fullName} onChange={(e) => setFullName(e.target.value)} placeholder="Full Name" className="input-luxury" />
          <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="Email Address" className="input-luxury" />
          <input value={phone} onChange={(e) => setPhone(e.target.value)} placeholder="Phone Number (for WhatsApp updates)" className="input-luxury" />
          <input type="password" required minLength={8} value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Password (min 8 chars)" className="input-luxury" />
          <button type="submit" disabled={loading} className="btn-emerald w-full">{loading ? 'Creating...' : 'Create Account'}</button>
        </form>
        <p className="text-center text-xs text-charcoal-muted">
          Already have an account? <Link to="/login" className="text-maroon font-semibold hover:underline">Sign In</Link>
        </p>
      </div>
    </div>
  );
}

export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const { toast } = useUIStore();
  const token = params.get('token') || '';
  const [email, setEmail] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [manualToken, setManualToken] = useState(token);

  const requestReset = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const { data } = await api.post('/auth/forgot-password', { email });
      toast(data.message, 'info');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const confirmReset = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const { data } = await api.post('/auth/reset-password', { token: manualToken, newPassword });
      toast(data.message, 'success');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  return (
    <div className="min-h-[70vh] flex items-center justify-center px-4 py-16">
      <div className="w-full max-w-md card-luxury p-8 space-y-6">
        <h1 className="font-display text-3xl text-emerald-deep text-center">Password Reset</h1>
        {!token ? (
          <form onSubmit={requestReset} className="space-y-4">
            <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="Account Email" className="input-luxury" />
            <button type="submit" className="btn-emerald w-full">Send Reset Link</button>
          </form>
        ) : (
          <form onSubmit={confirmReset} className="space-y-4">
            <input required value={manualToken} onChange={(e) => setManualToken(e.target.value)} placeholder="Reset Token" className="input-luxury" />
            <input type="password" required minLength={8} value={newPassword} onChange={(e) => setNewPassword(e.target.value)} placeholder="New Password (min 8 chars)" className="input-luxury" />
            <button type="submit" className="btn-emerald w-full">Update Password</button>
          </form>
        )}
      </div>
    </div>
  );
}
