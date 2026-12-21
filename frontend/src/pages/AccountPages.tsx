import { useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { FileText, Package, Search, Trash2, Truck } from 'lucide-react';
import { api, apiErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { formatDate, formatINR, statusColor } from '@/lib/format';
import { ProductCard, type ProductCardData } from '@/components/ProductCard';

function RequireLogin() {
  return (
    <div className="mx-auto max-w-lg px-4 py-20 text-center">
      <h1 className="font-display text-4xl text-emerald-deep">Sign in required</h1>
      <Link to="/login" className="btn-emerald mt-6">Sign In</Link>
    </div>
  );
}

export function ProfilePage() {
  const { user, refreshUser, logout } = useAuthStore();
  const { toast } = useUIStore();
  const [fullName, setFullName] = useState(user?.fullName || '');
  const [phone, setPhone] = useState(user?.phone || '');
  const { data: notifs = [] } = useQuery({
    queryKey: ['my-notifs'],
    queryFn: () => api.get('/account/notifications').then((r) => r.data),
    enabled: !!user,
  });

  if (!user) return <RequireLogin />;

  const save = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.put('/account/me', { fullName, phone });
      await refreshUser();
      toast('Profile updated.', 'success');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  return (
    <div className="mx-auto max-w-6xl px-4 py-12 space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-4xl text-emerald-deep">My Account</h1>
          <p className="text-sm text-charcoal-muted">{user.email} • Role: <strong className="text-emerald-deep">{user.role}</strong></p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link to="/orders" className="btn-outline-dark text-xs py-2">My Orders</Link>
          <Link to="/addresses" className="btn-outline-dark text-xs py-2">Addresses</Link>
          <Link to="/wishlist" className="btn-outline-dark text-xs py-2">Wishlist</Link>
          <button onClick={logout} className="btn-outline-dark text-xs py-2 text-maroon border-maroon">Sign Out</button>
        </div>
      </div>
      <div className="grid md:grid-cols-2 gap-8">
        <form onSubmit={save} className="card-luxury p-6 space-y-4">
          <h2 className="font-display text-2xl text-emerald-deep">Profile Details</h2>
          <input value={fullName} onChange={(e) => setFullName(e.target.value)} placeholder="Full Name" className="input-luxury" />
          <input value={phone} onChange={(e) => setPhone(e.target.value)} placeholder="Phone" className="input-luxury" />
          <button type="submit" className="btn-emerald text-xs">Save Changes</button>
        </form>
        <div className="card-luxury p-6 space-y-3">
          <h2 className="font-display text-2xl text-emerald-deep">Notifications</h2>
          {notifs.length === 0 ? (
            <p className="text-xs text-charcoal-muted">No notifications yet.</p>
          ) : (
            <div className="space-y-2 max-h-64 overflow-y-auto">
              {notifs.map((n: { id: number; subject: string; body: string; createdAt: string }) => (
                <div key={n.id} className="border-b border-silver/50 pb-2 text-xs">
                  <div className="font-semibold text-emerald-deep">{n.subject}</div>
                  <div className="text-charcoal-soft">{n.body}</div>
                  <div className="text-[10px] text-charcoal-muted mt-0.5">{formatDate(n.createdAt)}</div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

export function AddressesPage() {
  const { user } = useAuthStore();
  const { toast } = useUIStore();
  const qc = useQueryClient();
  const [form, setForm] = useState({ label: 'Home', recipientName: '', phone: '', line1: '', city: '', state: 'Maharashtra', pincode: '' });
  const { data: list = [] } = useQuery({ queryKey: ['addresses'], queryFn: () => api.get('/account/addresses').then((r) => r.data), enabled: !!user });
  if (!user) return <RequireLogin />;

  const add = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/account/addresses', { ...form, isDefault: list.length === 0 });
      qc.invalidateQueries({ queryKey: ['addresses'] });
      toast('Address saved.', 'success');
      setForm({ label: 'Home', recipientName: '', phone: '', line1: '', city: '', state: 'Maharashtra', pincode: '' });
    } catch (err) { toast(apiErrorMessage(err), 'error'); }
  };

  return (
    <div className="mx-auto max-w-5xl px-4 py-12 grid md:grid-cols-2 gap-8">
      <div className="space-y-3">
        <h1 className="font-display text-4xl text-emerald-deep mb-4">Saved Addresses</h1>
        {list.length === 0 ? <p className="text-sm text-charcoal-muted">No saved addresses yet.</p> : list.map((a: { id: number; label: string; recipientName: string; line1: string; city: string; state: string; pincode: string; phone: string }) => (
          <div key={a.id} className="card-luxury p-4 flex justify-between gap-2 text-sm">
            <div>
              <div className="font-semibold text-emerald-deep">{a.label} — {a.recipientName}</div>
              <div className="text-charcoal-soft">{a.line1}, {a.city}, {a.state} - {a.pincode}</div>
              <div className="text-xs text-charcoal-muted">Ph: {a.phone}</div>
            </div>
            <button onClick={async () => { await api.delete(`/account/addresses/${a.id}`); qc.invalidateQueries({ queryKey: ['addresses'] }); }} className="text-charcoal-muted hover:text-maroon"><Trash2 className="h-4 w-4" /></button>
          </div>
        ))}
      </div>
      <form onSubmit={add} className="card-luxury p-6 space-y-3 h-fit">
        <h2 className="font-display text-2xl text-emerald-deep">Add New Address</h2>
        <input required value={form.label} onChange={(e) => setForm({ ...form, label: e.target.value })} placeholder="Label (Home/Office)" className="input-luxury" />
        <input required value={form.recipientName} onChange={(e) => setForm({ ...form, recipientName: e.target.value })} placeholder="Recipient Name" className="input-luxury" />
        <input required value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} placeholder="Phone" className="input-luxury" />
        <input required value={form.line1} onChange={(e) => setForm({ ...form, line1: e.target.value })} placeholder="Address Line 1" className="input-luxury" />
        <div className="grid grid-cols-2 gap-2">
          <input required value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} placeholder="City" className="input-luxury" />
          <input required value={form.state} onChange={(e) => setForm({ ...form, state: e.target.value })} placeholder="State" className="input-luxury" />
        </div>
        <input required value={form.pincode} onChange={(e) => setForm({ ...form, pincode: e.target.value })} placeholder="Pincode" className="input-luxury" />
        <button type="submit" className="btn-emerald w-full text-xs">Save Address</button>
      </form>
    </div>
  );
}

export function WishlistPage() {
  const { user } = useAuthStore();
  const { data: items = [] } = useQuery({ queryKey: ['wishlist'], queryFn: () => api.get('/account/wishlist').then((r) => r.data), enabled: !!user });
  if (!user) return <RequireLogin />;
  return (
    <div className="mx-auto max-w-7xl px-4 py-12">
      <h1 className="font-display text-4xl text-emerald-deep mb-8">My Wishlist</h1>
      {items.length === 0 ? <p className="text-sm text-charcoal-muted">Your wishlist is empty. Save your favorite silver creations.</p> : (
        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-6">
          {items.map((p: ProductCardData) => <ProductCard key={p.id} product={p} />)}
        </div>
      )}
    </div>
  );
}

export function OrdersPage() {
  const { user } = useAuthStore();
  const { data: orders = [] } = useQuery({ queryKey: ['my-orders'], queryFn: () => api.get('/orders').then((r) => r.data), enabled: !!user });
  if (!user) return <RequireLogin />;
  return (
    <div className="mx-auto max-w-5xl px-4 py-12">
      <h1 className="font-display text-4xl text-emerald-deep mb-8">My Orders</h1>
      {orders.length === 0 ? (
        <div className="card-luxury p-12 text-center"><Package className="mx-auto h-10 w-10 text-silver-muted mb-2" /><p className="text-sm text-charcoal-muted">No orders yet.</p></div>
      ) : (
        <div className="space-y-4">
          {orders.map((o: { orderNumber: string; createdAt: string; totalAmount: number; status: string; paymentStatus: string; silverRate999Snapshot: number; isDemo?: boolean }) => (
            <Link key={o.orderNumber} to={`/orders/${o.orderNumber}`} className="card-luxury p-5 flex flex-wrap items-center justify-between gap-4 hover:border-gold">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-display text-2xl font-semibold text-emerald-deep">{o.orderNumber}</span>
                  {o.isDemo && <span className="badge-demo">DEMO</span>}
                </div>
                <div className="text-xs text-charcoal-muted mt-0.5">{formatDate(o.createdAt)} • Rate Snapshot: {formatINR(o.silverRate999Snapshot)}/g</div>
              </div>
              <div className="flex items-center gap-3">
                <span className={`rounded-sm border px-2 py-0.5 text-[11px] font-bold uppercase ${statusColor(o.status)}`}>{o.status}</span>
                <span className={`rounded-sm border px-2 py-0.5 text-[11px] font-bold uppercase ${statusColor(o.paymentStatus)}`}>{o.paymentStatus}</span>
                <span className="font-bold text-emerald-deep tabular-nums">{formatINR(o.totalAmount)}</span>
              </div>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}

export function OrderDetailPage() {
  const { orderNumber } = useParams();
  const { user, accessToken } = useAuthStore();
  const { toast } = useUIStore();
  const qc = useQueryClient();
  const { data: order, isLoading } = useQuery({
    queryKey: ['order-detail', orderNumber],
    queryFn: () => api.get(`/orders/${orderNumber}`).then((r) => r.data),
    enabled: !!user && !!orderNumber,
  });

  if (!user) return <RequireLogin />;
  if (isLoading || !order) return <div className="mx-auto max-w-5xl px-4 py-12"><div className="h-72 skeleton" /></div>;

  const openInvoice = async () => {
    const res = await fetch(`/api/v1/orders/${order.orderNumber}/invoice`, {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    const html = await res.text();
    const w = window.open('', '_blank');
    if (w) { w.document.write(html); w.document.close(); }
  };

  return (
    <div className="mx-auto max-w-5xl px-4 py-12 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-4xl text-emerald-deep">Order {order.orderNumber}</h1>
          <p className="text-xs text-charcoal-muted mt-1">
            Immutable Silver Rate Snapshot (999/g): <strong>{formatINR(order.silverRate999Snapshot)}</strong> • Placed {formatDate(order.createdAt)}
          </p>
        </div>
        <div className="flex gap-2">
          <button onClick={openInvoice} className="btn-outline-dark text-xs py-2"><FileText className="h-3.5 w-3.5" /> GST Invoice</button>
          {['PENDING_PAYMENT', 'CONFIRMED', 'PROCESSING'].includes(order.status) && (
            <button
              onClick={async () => {
                try {
                  await api.post(`/orders/${order.orderNumber}/cancel`, { reason: 'Requested by customer' });
                  qc.invalidateQueries({ queryKey: ['order-detail', orderNumber] });
                  toast('Order cancelled.', 'info');
                } catch (err) { toast(apiErrorMessage(err), 'error'); }
              }}
              className="btn-outline-dark text-xs py-2 text-maroon border-maroon"
            >
              Cancel Order
            </button>
          )}
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        <span className={`rounded-sm border px-2.5 py-1 text-xs font-bold uppercase ${statusColor(order.status)}`}>{order.status}</span>
        <span className={`rounded-sm border px-2.5 py-1 text-xs font-bold uppercase ${statusColor(order.paymentStatus)}`}>{order.paymentStatus}</span>
        {order.isDemo && <span className="badge-demo">DEMO ORDER</span>}
      </div>

      <div className="card-luxury p-6 space-y-3">
        <h2 className="font-display text-2xl text-emerald-deep">Items (Locked Price Snapshot)</h2>
        {order.items.map((it: { id: number; productName: string; sku: string; purityLabel: string; hallmark: string; netWeightGrams: number; metalCost: number; makingCharge: number; quantity: number; lineTotal: number }) => (
          <div key={it.id} className="flex flex-wrap justify-between gap-2 border-b border-silver/50 pb-3 text-sm">
            <div>
              <div className="font-semibold text-emerald-deep">{it.productName} × {it.quantity}</div>
              <div className="text-xs text-charcoal-muted">SKU: {it.sku} • {it.purityLabel} • {it.hallmark} • Net: {it.netWeightGrams}g</div>
              <div className="text-[11px] text-charcoal-muted">Metal: {formatINR(it.metalCost)} | Making: {formatINR(it.makingCharge)}</div>
            </div>
            <div className="font-bold text-emerald-deep tabular-nums">{formatINR(it.lineTotal)}</div>
          </div>
        ))}
        <div className="text-right space-y-1 text-sm pt-2">
          <div>Subtotal: {formatINR(order.subtotalAmount)}</div>
          <div>Discount: -{formatINR(order.discountAmount)}</div>
          <div>GST: {formatINR(order.taxAmount)}</div>
          <div>Shipping: {formatINR(order.shippingAmount)}</div>
          <div className="font-bold text-lg text-emerald-deep">Total: {formatINR(order.totalAmount)}</div>
        </div>
      </div>

      <div className="grid md:grid-cols-2 gap-6">
        <div className="card-luxury p-6 space-y-2">
          <h2 className="font-display text-2xl text-emerald-deep">Status Timeline</h2>
          {order.history.map((h: { id: number; toStatus: string; reason: string; createdAt: string }) => (
            <div key={h.id} className="border-l-2 border-gold pl-3 py-1 text-xs">
              <div className="font-bold text-emerald-deep">{h.toStatus}</div>
              <div className="text-charcoal-soft">{h.reason}</div>
              <div className="text-[10px] text-charcoal-muted">{formatDate(h.createdAt)}</div>
            </div>
          ))}
        </div>
        <div className="card-luxury p-6 space-y-2">
          <h2 className="font-display text-2xl text-emerald-deep flex items-center gap-2"><Truck className="h-5 w-5" /> Shipments</h2>
          {order.shipments.length === 0 ? <p className="text-xs text-charcoal-muted">Shipment not created yet.</p> : order.shipments.map((s: { id: number; mode: string; status: string; awbCode?: string; courierName?: string; events: { id: number; status: string; activity: string; eventTime: string }[] }) => (
            <div key={s.id} className="text-xs space-y-1 border-b border-silver/50 pb-3">
              <div className="flex items-center gap-2">
                <span className="font-bold text-emerald-deep">{s.courierName}</span>
                {s.mode === 'SIMULATED' && <span className="badge-simulated">SIMULATED</span>}
              </div>
              <div>Status: <strong>{s.status}</strong> • AWB: <strong>{s.awbCode || 'Pending'}</strong></div>
              {s.events.map((ev) => (
                <div key={ev.id} className="text-[11px] text-charcoal-muted pl-2 border-l border-silver">{ev.status}: {ev.activity}</div>
              ))}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

export function TrackOrderPage() {
  const [params] = useSearchParams();
  const [orderNum, setOrderNum] = useState(params.get('order') || '');
  const [result, setResult] = useState<{
    orderNumber: string; status: string; paymentStatus: string; destinationCity: string;
    history: { toStatus: string; reason: string; createdAt: string }[];
    shipments: { id: number; mode: string; status: string; awbCode?: string; courierName?: string; events: { id: number; status: string; activity: string }[] }[];
  } | null>(null);
  const { toast } = useUIStore();

  const search = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const { data } = await api.get(`/orders/track/${encodeURIComponent(orderNum.trim())}`);
      setResult(data);
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
      setResult(null);
    }
  };

  return (
    <div className="mx-auto max-w-3xl px-4 py-16">
      <h1 className="font-display text-4xl sm:text-5xl text-emerald-deep text-center">Track Your Order</h1>
      <p className="text-sm text-charcoal-muted text-center mt-2 mb-8">Enter your PUNNYAI order number (e.g. PJ...)</p>
      <form onSubmit={search} className="flex gap-2 mb-8">
        <input required value={orderNum} onChange={(e) => setOrderNum(e.target.value)} placeholder="Order Number" className="input-luxury" />
        <button type="submit" className="btn-emerald shrink-0"><Search className="h-4 w-4" /> Track</button>
      </form>
      {result && (
        <div className="card-luxury p-6 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="font-display text-3xl text-emerald-deep">{result.orderNumber}</h2>
              <p className="text-xs text-charcoal-muted">Destination: {result.destinationCity}</p>
            </div>
            <span className={`rounded-sm border px-2.5 py-1 text-xs font-bold uppercase ${statusColor(result.status)}`}>{result.status}</span>
          </div>
          <div className="space-y-2 border-t border-silver pt-4">
            <h3 className="text-xs font-bold uppercase tracking-wider text-emerald-deep">Order Updates</h3>
            {result.history.map((h, i) => (
              <div key={i} className="border-l-2 border-gold pl-3 py-1 text-xs">
                <span className="font-bold text-emerald-deep">{h.toStatus}</span> — {h.reason}
                <div className="text-[10px] text-charcoal-muted">{formatDate(h.createdAt)}</div>
              </div>
            ))}
          </div>
          {result.shipments?.length > 0 && (
            <div className="space-y-2 border-t border-silver pt-4">
              <h3 className="text-xs font-bold uppercase tracking-wider text-emerald-deep">Shipment Tracking</h3>
              {result.shipments.map((s) => (
                <div key={s.id} className="text-xs space-y-1">
                  <div>{s.courierName} {s.mode === 'SIMULATED' && <span className="badge-simulated ml-1">SIMULATED</span>} — AWB: <strong>{s.awbCode || 'Pending'}</strong> ({s.status})</div>
                  {s.events.map((ev) => <div key={ev.id} className="text-charcoal-muted pl-2">• {ev.status}: {ev.activity}</div>)}
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
