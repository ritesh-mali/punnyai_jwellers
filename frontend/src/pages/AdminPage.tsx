import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  LayoutDashboard, Package, Coins, Boxes, ShoppingCart, Building2, Tag, Star,
  FileSpreadsheet, Settings, ShieldCheck, Trash2, Upload, Truck, RefreshCw, ArrowLeft, Bell,
} from 'lucide-react';
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip } from 'recharts';
import { api, apiErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { formatDate, formatINR, statusColor } from '@/lib/format';

type Tab =
  | 'dashboard' | 'products' | 'rates' | 'inventory' | 'orders'
  | 'wholesale' | 'coupons' | 'reviews' | 'reports' | 'settings' | 'audit' | 'notifications';

export function AdminPage() {
  const { user, accessToken } = useAuthStore();
  const { toast } = useUIStore();
  const qc = useQueryClient();
  const [tab, setTab] = useState<Tab>('dashboard');

  // Forms
  const [newRate, setNewRate] = useState('');
  const [rateNote, setRateNote] = useState('');
  const [prodForm, setProdForm] = useState({
    sku: '', name: '', categoryId: '', purityId: '', hallmark: '', netWeightGrams: '10.0',
    makingChargeValue: '45', wastagePercent: '4', otherCharges: '100', marginPercent: '18',
    modelType: 'curb-chain', initialFinishedStock: '10',
  });
  const [couponForm, setCouponForm] = useState({ code: '', description: '', discountType: 'PERCENT', discountValue: '10', minOrderAmount: '1000' });
  const [settingsDraft, setSettingsDraft] = useState<Record<string, string>>({});

  const isStaff = user && (user.role === 'ADMIN' || user.role === 'STAFF');

  const { data: dash } = useQuery({ queryKey: ['adm-dash'], queryFn: () => api.get('/admin/dashboard').then((r) => r.data), enabled: !!isStaff && tab === 'dashboard' });
  const { data: products = [] } = useQuery({ queryKey: ['adm-prods'], queryFn: () => api.get('/admin/products').then((r) => r.data), enabled: !!isStaff && tab === 'products' });
  const { data: categories = [] } = useQuery({ queryKey: ['adm-cats'], queryFn: () => api.get('/admin/categories').then((r) => r.data), enabled: !!isStaff && tab === 'products' });
  const { data: purities = [] } = useQuery({ queryKey: ['adm-pur'], queryFn: () => api.get('/admin/purities').then((r) => r.data), enabled: !!isStaff && tab === 'products' });
  const { data: rates = [] } = useQuery({ queryKey: ['adm-rates'], queryFn: () => api.get('/admin/rates').then((r) => r.data), enabled: !!isStaff && tab === 'rates' });
  const { data: invData } = useQuery({ queryKey: ['adm-inv'], queryFn: () => api.get('/admin/inventory').then((r) => r.data), enabled: !!isStaff && tab === 'inventory' });
  const { data: orders = [] } = useQuery({ queryKey: ['adm-orders'], queryFn: () => api.get('/admin/orders').then((r) => r.data), enabled: !!isStaff && tab === 'orders' });
  const { data: wholesale = [] } = useQuery({ queryKey: ['adm-ws'], queryFn: () => api.get('/admin/wholesale').then((r) => r.data), enabled: !!isStaff && tab === 'wholesale' });
  const { data: coupons = [] } = useQuery({ queryKey: ['adm-coupons'], queryFn: () => api.get('/admin/coupons').then((r) => r.data), enabled: !!isStaff && tab === 'coupons' });
  const { data: reviews = [] } = useQuery({ queryKey: ['adm-reviews'], queryFn: () => api.get('/admin/reviews').then((r) => r.data), enabled: !!isStaff && tab === 'reviews' });
  const { data: settings = [] } = useQuery({ queryKey: ['adm-settings'], queryFn: () => api.get('/admin/settings').then((r) => r.data), enabled: !!isStaff && tab === 'settings' });
  const { data: auditLogs = [] } = useQuery({ queryKey: ['adm-audit'], queryFn: () => api.get('/admin/audit-logs').then((r) => r.data), enabled: !!isStaff && tab === 'audit' });
  const { data: notifs = [] } = useQuery({ queryKey: ['adm-notifs'], queryFn: () => api.get('/admin/notifications').then((r) => r.data), enabled: !!isStaff && tab === 'notifications' });

  if (!isStaff) {
    return (
      <div className="mx-auto max-w-lg px-4 py-24 text-center">
        <ShieldCheck className="mx-auto h-10 w-10 text-maroon mb-3" />
        <h1 className="font-display text-4xl text-emerald-deep">Admin Access Required</h1>
        <p className="text-sm text-charcoal-muted mt-2 mb-6">Sign in with an ADMIN or STAFF account to access the management panel.</p>
        <Link to="/login?next=/admin" className="btn-emerald">Sign In</Link>
      </div>
    );
  }

  const downloadReport = async (type: string, format: 'csv' | 'xlsx') => {
    try {
      const res = await fetch(`/api/v1/admin/reports/${type}/export?format=${format}`, {
        headers: { Authorization: `Bearer ${accessToken}` },
      });
      if (!res.ok) throw new Error('Download failed');
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `punnyai-${type}.${format}`;
      a.click();
      URL.revokeObjectURL(url);
      toast(`Downloaded ${type} report (${format.toUpperCase()})`, 'success');
    } catch {
      toast('Report export failed.', 'error');
    }
  };

  const navItems: { id: Tab; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
    { id: 'dashboard', label: 'Dashboard', icon: LayoutDashboard },
    { id: 'products', label: 'Products', icon: Package },
    { id: 'rates', label: 'Silver Rates', icon: Coins },
    { id: 'inventory', label: 'Inventory', icon: Boxes },
    { id: 'orders', label: 'Orders & Shipping', icon: ShoppingCart },
    { id: 'wholesale', label: 'Wholesale', icon: Building2 },
    { id: 'coupons', label: 'Coupons', icon: Tag },
    { id: 'reviews', label: 'Reviews', icon: Star },
    { id: 'reports', label: 'Reports', icon: FileSpreadsheet },
    { id: 'notifications', label: 'Notifications', icon: Bell },
    { id: 'settings', label: 'Settings', icon: Settings },
    { id: 'audit', label: 'Audit Logs', icon: ShieldCheck },
  ];

  const chartData = (dash?.recentOrders ?? []).map((o: { orderNumber: string; total: number }) => ({
    name: o.orderNumber.slice(-5),
    total: Number(o.total),
  }));

  return (
    <div className="min-h-screen bg-ivory flex flex-col lg:flex-row">
      {/* Sidebar */}
      <aside className="lg:w-64 bg-emerald-dark text-ivory shrink-0 border-r border-gold/25">
        <div className="p-5 border-b border-gold/20 flex items-center justify-between">
          <div>
            <div className="font-display text-2xl font-semibold text-gold tracking-wider">PUNNYAI</div>
            <div className="text-[10px] uppercase tracking-[0.25em] text-silver/80">Admin Panel • {user.role}</div>
          </div>
          <Link to="/" className="text-silver hover:text-gold" title="Back to Store"><ArrowLeft className="h-4 w-4" /></Link>
        </div>
        <nav className="p-3 flex lg:flex-col gap-1 overflow-x-auto">
          {navItems.map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              onClick={() => setTab(id)}
              className={`flex items-center gap-2.5 rounded-sm px-3 py-2 text-xs font-medium whitespace-nowrap transition ${
                tab === id ? 'bg-gold text-emerald-dark font-semibold' : 'text-silver/90 hover:bg-emerald-deep hover:text-ivory'
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" /> {label}
            </button>
          ))}
        </nav>
      </aside>

      {/* Main */}
      <main className="flex-1 p-5 sm:p-8 overflow-x-hidden">
        {tab === 'dashboard' && dash && (
          <div className="space-y-6">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div>
                <h1 className="font-display text-4xl text-emerald-deep">Executive Dashboard</h1>
                <div className="mt-1 flex flex-wrap gap-2 text-[11px]">
                  <span className="badge-simulated">Razorpay: {dash.razorpayMode}</span>
                  <span className="badge-simulated">Shiprocket: {dash.shiprocketMode}</span>
                  <span className="badge-simulated">WhatsApp: {dash.whatsappMode}</span>
                </div>
              </div>
              {user.role === 'ADMIN' && dash.demoProductCount > 0 && (
                <button
                  onClick={async () => {
                    if (!confirm('Remove or archive all DEMO seed products?')) return;
                    try {
                      const { data } = await api.post('/admin/demo/remove');
                      toast(data.message, 'success');
                      qc.invalidateQueries({ queryKey: ['adm-dash'] });
                      qc.invalidateQueries({ queryKey: ['adm-prods'] });
                    } catch (err) { toast(apiErrorMessage(err), 'error'); }
                  }}
                  className="btn-outline-dark text-xs py-2 border-maroon text-maroon hover:bg-maroon hover:text-ivory"
                >
                  <Trash2 className="h-3.5 w-3.5" /> Remove All DEMO Products ({dash.demoProductCount})
                </button>
              )}
            </div>

            <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
              {[
                ['Total Sales', formatINR(dash.totalSales)],
                ['Total Orders', dash.totalOrders],
                ['Pending / Active Orders', dash.pendingOrders],
                ['999 Silver Rate/g', dash.currentRate999 ? formatINR(dash.currentRate999) : 'Not set'],
                ['Retail Customers', dash.totalCustomers],
                ['Wholesale Partners', dash.wholesaleCustomers],
                ['Pending Wholesale', dash.pendingWholesale],
                ['Low-Stock Alerts', dash.lowStockCount],
              ].map(([k, v]) => (
                <div key={String(k)} className="card-luxury p-5">
                  <div className="text-[11px] uppercase tracking-wider text-charcoal-muted">{k}</div>
                  <div className="mt-1.5 font-display text-3xl font-semibold text-emerald-deep tabular-nums">{v}</div>
                </div>
              ))}
            </div>

            <div className="grid lg:grid-cols-12 gap-6">
              <div className="lg:col-span-5 card-luxury p-5">
                <h2 className="font-display text-2xl text-emerald-deep mb-3">Recent Order Values</h2>
                {chartData.length === 0 ? <p className="text-xs text-charcoal-muted py-12 text-center">No orders yet.</p> : (
                  <div className="h-56">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={chartData}>
                        <XAxis dataKey="name" fontSize={11} />
                        <YAxis fontSize={11} />
                        <Tooltip />
                        <Bar dataKey="total" fill="#0E3B34" radius={[3, 3, 0, 0]} />
                      </BarChart>
                    </ResponsiveContainer>
                  </div>
                )}
              </div>
              <div className="lg:col-span-7 card-luxury p-5 overflow-x-auto">
                <h2 className="font-display text-2xl text-emerald-deep mb-3">Recent Orders</h2>
                <table className="w-full text-xs">
                  <thead><tr className="border-b border-silver text-left uppercase text-charcoal-muted"><th className="py-2">Order</th><th>Customer</th><th>Status</th><th>Payment</th><th className="text-right">Total</th></tr></thead>
                  <tbody>
                    {(dash.recentOrders ?? []).map((o: { orderNumber: string; customer: string; status: string; paymentStatus: string; total: number }) => (
                      <tr key={o.orderNumber} className="border-b border-silver/40">
                        <td className="py-2 font-semibold text-emerald-deep">{o.orderNumber}</td>
                        <td>{o.customer}</td>
                        <td><span className={`rounded-sm border px-1.5 py-0.5 text-[10px] font-bold ${statusColor(o.status)}`}>{o.status}</span></td>
                        <td>{o.paymentStatus}</td>
                        <td className="text-right font-semibold tabular-nums">{formatINR(o.total)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        )}

        {tab === 'rates' && (
          <div className="space-y-6">
            <h1 className="font-display text-4xl text-emerald-deep">Silver Rate Management & History</h1>
            <form
              onSubmit={async (e) => {
                e.preventDefault();
                try {
                  await api.post('/admin/rates', { ratePerGram999: Number(newRate), notes: rateNote, source: 'MANUAL' });
                  toast('999 silver rate updated! Catalog prices recalculated; old order snapshots stay unchanged.', 'success');
                  setNewRate(''); setRateNote('');
                  qc.invalidateQueries({ queryKey: ['adm-rates'] });
                  qc.invalidateQueries({ queryKey: ['rate-current'] });
                  qc.invalidateQueries({ queryKey: ['products'] });
                } catch (err) { toast(apiErrorMessage(err), 'error'); }
              }}
              className="card-luxury p-6 flex flex-wrap gap-3 items-end"
            >
              <div>
                <label className="block text-xs font-semibold uppercase mb-1">New 999 Silver Rate (₹/gram)</label>
                <input type="number" step="0.01" required value={newRate} onChange={(e) => setNewRate(e.target.value)} placeholder="e.g. 125.00" className="input-luxury w-48" />
              </div>
              <div className="flex-1 min-w-[200px]">
                <label className="block text-xs font-semibold uppercase mb-1">Notes / Source Reference</label>
                <input value={rateNote} onChange={(e) => setRateNote(e.target.value)} placeholder="Morning bullion desk rate" className="input-luxury" />
              </div>
              <button type="submit" className="btn-emerald text-xs">Update Active Rate</button>
            </form>
            <div className="card-luxury p-5 overflow-x-auto">
              <table className="w-full text-xs">
                <thead><tr className="border-b border-silver text-left uppercase text-charcoal-muted"><th className="py-2">Rate (999/g)</th><th>Source</th><th>Status</th><th>Notes</th><th>Effective From</th></tr></thead>
                <tbody>
                  {rates.map((r: { id: number; ratePerGram999: number; source: string; active: boolean; isDemo: boolean; notes: string; effectiveFrom: string }) => (
                    <tr key={r.id} className="border-b border-silver/40">
                      <td className="py-2.5 font-bold text-emerald-deep tabular-nums">{formatINR(r.ratePerGram999)}</td>
                      <td>{r.source} {r.isDemo && <span className="badge-demo ml-1">DEMO</span>}</td>
                      <td>{r.active ? <span className="text-emerald-deep font-bold">ACTIVE</span> : 'Historical'}</td>
                      <td>{r.notes || '—'}</td>
                      <td>{formatDate(r.effectiveFrom)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {tab === 'products' && (
          <div className="space-y-6">
            <h1 className="font-display text-4xl text-emerald-deep">Product Management</h1>
            <form
              onSubmit={async (e) => {
                e.preventDefault();
                try {
                  await api.post('/admin/products', {
                    ...prodForm,
                    categoryId: Number(prodForm.categoryId),
                    purityId: Number(prodForm.purityId),
                    netWeightGrams: Number(prodForm.netWeightGrams),
                    makingChargeValue: Number(prodForm.makingChargeValue),
                    wastagePercent: Number(prodForm.wastagePercent),
                    otherCharges: Number(prodForm.otherCharges),
                    marginPercent: Number(prodForm.marginPercent),
                    initialFinishedStock: Number(prodForm.initialFinishedStock),
                  });
                  toast('Product created.', 'success');
                  qc.invalidateQueries({ queryKey: ['adm-prods'] });
                } catch (err) { toast(apiErrorMessage(err), 'error'); }
              }}
              className="card-luxury p-6 space-y-3"
            >
              <h2 className="font-display text-2xl text-emerald-deep">Create Product (Explicit Purity & Hallmark Required)</h2>
              <div className="grid sm:grid-cols-3 lg:grid-cols-4 gap-3 text-xs">
                <input required value={prodForm.sku} onChange={(e) => setProdForm({ ...prodForm, sku: e.target.value })} placeholder="SKU *" className="input-luxury" />
                <input required value={prodForm.name} onChange={(e) => setProdForm({ ...prodForm, name: e.target.value })} placeholder="Product Name *" className="input-luxury" />
                <select required value={prodForm.categoryId} onChange={(e) => setProdForm({ ...prodForm, categoryId: e.target.value })} className="input-luxury">
                  <option value="">Category *</option>
                  {categories.map((c: { id: number; name: string }) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
                <select required value={prodForm.purityId} onChange={(e) => setProdForm({ ...prodForm, purityId: e.target.value })} className="input-luxury">
                  <option value="">Explicit Purity *</option>
                  {purities.map((p: { id: number; label: string }) => <option key={p.id} value={p.id}>{p.label}</option>)}
                </select>
                <input required value={prodForm.hallmark} onChange={(e) => setProdForm({ ...prodForm, hallmark: e.target.value })} placeholder="Hallmark Status *" className="input-luxury" />
                <input type="number" step="0.001" required value={prodForm.netWeightGrams} onChange={(e) => setProdForm({ ...prodForm, netWeightGrams: e.target.value })} placeholder="Net Wt (g)" className="input-luxury" />
                <input type="number" step="0.01" value={prodForm.makingChargeValue} onChange={(e) => setProdForm({ ...prodForm, makingChargeValue: e.target.value })} placeholder="Making/g (₹)" className="input-luxury" />
                <input type="number" step="0.01" value={prodForm.wastagePercent} onChange={(e) => setProdForm({ ...prodForm, wastagePercent: e.target.value })} placeholder="Wastage %" className="input-luxury" />
                <input type="number" step="0.01" value={prodForm.otherCharges} onChange={(e) => setProdForm({ ...prodForm, otherCharges: e.target.value })} placeholder="Other Charges (₹)" className="input-luxury" />
                <input type="number" step="0.01" value={prodForm.marginPercent} onChange={(e) => setProdForm({ ...prodForm, marginPercent: e.target.value })} placeholder="Margin %" className="input-luxury" />
                <select value={prodForm.modelType} onChange={(e) => setProdForm({ ...prodForm, modelType: e.target.value })} className="input-luxury">
                  {['curb-chain', 'rope-chain', 'band-ring', 'solitaire-ring', 'payal', 'kada', 'necklace', 'pooja-diya'].map((m) => <option key={m} value={m}>{m}</option>)}
                </select>
                <input type="number" value={prodForm.initialFinishedStock} onChange={(e) => setProdForm({ ...prodForm, initialFinishedStock: e.target.value })} placeholder="Initial Stock" className="input-luxury" />
              </div>
              <button type="submit" className="btn-emerald text-xs">Create Product</button>
            </form>

            <div className="card-luxury p-5 overflow-x-auto">
              <table className="w-full text-xs">
                <thead><tr className="border-b border-silver text-left uppercase text-charcoal-muted"><th className="py-2">SKU</th><th>Name</th><th>Purity</th><th>Wt (g)</th><th>Price</th><th>Stock</th><th>Status</th><th>Actions</th></tr></thead>
                <tbody>
                  {products.map((p: { id: number; sku: string; name: string; purityCode: string; netWeightGrams: number; price: { finalPrice: number }; availableStock: number; status: string; isDemo: boolean }) => (
                    <tr key={p.id} className="border-b border-silver/40">
                      <td className="py-2.5 font-mono">{p.sku}</td>
                      <td>{p.name} {p.isDemo && <span className="badge-demo ml-1">DEMO</span>}</td>
                      <td>{p.purityCode}</td>
                      <td className="tabular-nums">{p.netWeightGrams}</td>
                      <td className="font-semibold tabular-nums">{formatINR(p.price?.finalPrice)}</td>
                      <td>{p.availableStock}</td>
                      <td>{p.status}</td>
                      <td className="flex gap-2 py-2">
                        <label className="cursor-pointer text-emerald-deep hover:underline inline-flex items-center gap-1">
                          <Upload className="h-3 w-3" /> Media
                          <input type="file" className="hidden" onChange={async (e) => {
                            const f = e.target.files?.[0];
                            if (!f) return;
                            const fd = new FormData();
                            fd.append('mediaType', f.name.endsWith('.glb') ? 'MODEL_GLB' : f.type.startsWith('video') ? 'VIDEO' : 'IMAGE');
                            fd.append('file', f);
                            try { await api.post(`/admin/products/${p.id}/media`, fd, { headers: { 'Content-Type': 'multipart/form-data' } }); toast('Media uploaded.', 'success'); qc.invalidateQueries({ queryKey: ['adm-prods'] }); }
                            catch (err) { toast(apiErrorMessage(err), 'error'); }
                          }} />
                        </label>
                        {p.status !== 'ARCHIVED' && (
                          <button onClick={async () => { await api.post(`/admin/products/${p.id}/archive`); toast('Archived (preserved for orders).', 'info'); qc.invalidateQueries({ queryKey: ['adm-prods'] }); }} className="text-maroon hover:underline">Archive</button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {tab === 'inventory' && invData && (
          <div className="space-y-6">
            <h1 className="font-display text-4xl text-emerald-deep">Inventory (Raw / WIP / Finished / Damaged)</h1>
            <div className="card-luxury p-5 overflow-x-auto">
              <table className="w-full text-xs">
                <thead><tr className="border-b border-silver text-left uppercase text-charcoal-muted"><th className="py-2">SKU</th><th>Product</th><th>Raw</th><th>WIP</th><th>Finished</th><th>Reserved</th><th>Available</th><th>Damaged</th><th>Adjust</th></tr></thead>
                <tbody>
                  {invData.items.map((i: { id: number; sku: string; productName: string; variantLabel: string; rawQty: number; wipQty: number; finishedQty: number; reservedQty: number; availableQty: number; damagedQty: number; lowStock: boolean }) => (
                    <tr key={i.id} className={`border-b border-silver/40 ${i.lowStock ? 'bg-maroon/5' : ''}`}>
                      <td className="py-2 font-mono">{i.sku}</td>
                      <td>{i.productName} <span className="text-charcoal-muted">({i.variantLabel})</span></td>
                      <td>{i.rawQty}</td><td>{i.wipQty}</td><td>{i.finishedQty}</td><td>{i.reservedQty}</td>
                      <td className="font-bold text-emerald-deep">{i.availableQty} {i.lowStock && <span className="badge-demo ml-1">LOW</span>}</td>
                      <td>{i.damagedQty}</td>
                      <td>
                        <button
                          onClick={async () => {
                            await api.post(`/admin/inventory/${i.id}/adjust`, { bucket: 'FINISHED', delta: 5, type: 'IN', notes: 'Quick restock +5' });
                            qc.invalidateQueries({ queryKey: ['adm-inv'] });
                            toast('Finished stock +5 recorded.', 'success');
                          }}
                          className="text-emerald-deep font-semibold hover:underline"
                        >
                          +5 Finished
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {tab === 'orders' && (
          <div className="space-y-6">
            <h1 className="font-display text-4xl text-emerald-deep">Orders, Shipping & Refunds</h1>
            {orders.length === 0 ? <div className="card-luxury p-10 text-sm text-charcoal-muted">No orders placed yet.</div> : orders.map((o: {
              id: number; orderNumber: string; customerEmail: string; totalAmount: number; status: string; paymentStatus: string;
              silverRate999Snapshot: number; isDemo?: boolean; shipments: { id: number; mode: string; status: string; awbCode?: string; labelUrl?: string; manifestUrl?: string }[];
            }) => (
              <div key={o.id} className="card-luxury p-5 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <span className="font-display text-2xl font-semibold text-emerald-deep">{o.orderNumber}</span>
                    {o.isDemo && <span className="badge-demo ml-2">DEMO</span>}
                    <div className="text-xs text-charcoal-muted">{o.customerEmail} • Rate Snapshot: {formatINR(o.silverRate999Snapshot)}/g • Total: <strong>{formatINR(o.totalAmount)}</strong></div>
                  </div>
                  <div className="flex flex-wrap gap-2 items-center">
                    <span className={`rounded-sm border px-2 py-0.5 text-[10px] font-bold uppercase ${statusColor(o.status)}`}>{o.status}</span>
                    <span className={`rounded-sm border px-2 py-0.5 text-[10px] font-bold uppercase ${statusColor(o.paymentStatus)}`}>{o.paymentStatus}</span>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2 text-xs pt-2 border-t border-silver/50">
                  {['PROCESSING', 'PACKED', 'SHIPPED', 'IN_TRANSIT', 'OUT_FOR_DELIVERY', 'DELIVERED'].map((st) => (
                    <button key={st} onClick={async () => {
                      try { await api.post(`/admin/orders/${o.orderNumber}/status`, { status: st, reason: 'Updated by admin' }); toast(`Order moved to ${st}`, 'success'); qc.invalidateQueries({ queryKey: ['adm-orders'] }); }
                      catch (err) { toast(apiErrorMessage(err), 'error'); }
                    }} className="rounded-sm border border-silver bg-white px-2.5 py-1 hover:border-emerald-deep hover:text-emerald-deep">→ {st}</button>
                  ))}

                  <button onClick={async () => {
                    try { await api.post(`/admin/orders/${o.id}/shipments`, { weightKg: 0.3 }); toast('Shipment created (order NOT marked SHIPPED).', 'success'); qc.invalidateQueries({ queryKey: ['adm-orders'] }); }
                    catch (err) { toast(apiErrorMessage(err), 'error'); }
                  }} className="btn-emerald text-[11px] py-1 px-3"><Truck className="h-3 w-3" /> Create Shipment</button>

                  {user.role === 'ADMIN' && (
                    <button onClick={async () => {
                      const amt = prompt('Refund amount in INR (blank for full refundable):');
                      try { await api.post(`/admin/orders/${o.id}/refund`, { amount: amt ? Number(amt) : null, reason: 'Admin refund' }); toast('Refund processed.', 'success'); qc.invalidateQueries({ queryKey: ['adm-orders'] }); }
                      catch (err) { toast(apiErrorMessage(err), 'error'); }
                    }} className="rounded-sm border border-maroon px-2.5 py-1 text-maroon hover:bg-maroon hover:text-ivory inline-flex items-center gap-1"><RefreshCw className="h-3 w-3" /> Refund</button>
                  )}
                </div>

                {o.shipments.map((s) => (
                  <div key={s.id} className="rounded-sm bg-ivory p-3 flex flex-wrap items-center justify-between gap-2 text-xs">
                    <div>
                      <span className="font-semibold">Shipment #{s.id}</span> {s.mode === 'SIMULATED' && <span className="badge-simulated ml-1">SIMULATED</span>}
                      <span className="ml-2">Status: <strong>{s.status}</strong> • AWB: <strong>{s.awbCode || '—'}</strong></span>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      <button onClick={async () => { await api.post(`/admin/shipments/${s.id}/awb`, {}); qc.invalidateQueries({ queryKey: ['adm-orders'] }); toast('AWB assigned.', 'success'); }} className="underline text-emerald-deep">Assign AWB</button>
                      <button onClick={async () => { await api.post(`/admin/shipments/${s.id}/label`); qc.invalidateQueries({ queryKey: ['adm-orders'] }); toast('Label generated.', 'success'); }} className="underline text-emerald-deep">Label</button>
                      <button onClick={async () => { await api.post(`/admin/shipments/${s.id}/manifest`); qc.invalidateQueries({ queryKey: ['adm-orders'] }); toast('Manifest generated.', 'success'); }} className="underline text-emerald-deep">Manifest</button>
                      <button onClick={async () => { await api.post(`/admin/shipments/${s.id}/pickup`); qc.invalidateQueries({ queryKey: ['adm-orders'] }); toast('Pickup scheduled.', 'success'); }} className="underline text-emerald-deep">Pickup</button>
                      <button onClick={async () => { await api.post(`/admin/shipments/${s.id}/rto`); qc.invalidateQueries({ queryKey: ['adm-orders'] }); toast('Marked RTO.', 'info'); }} className="underline text-maroon">RTO</button>
                    </div>
                  </div>
                ))}
              </div>
            ))}
          </div>
        )}

        {tab === 'wholesale' && (
          <div className="space-y-6">
            <h1 className="font-display text-4xl text-emerald-deep">Wholesale Enquiries & Approvals</h1>
            {wholesale.length === 0 ? <p className="text-sm text-charcoal-muted">No wholesale applications yet.</p> : wholesale.map(({ profile, documents }: { profile: { id: number; businessName: string; contactName: string; email: string; gstin?: string; status: string; discountPercent: number; minOrderQuantity: number }; documents: { id: number; docType: string; fileName: string; fileUrl: string }[] }) => (
              <div key={profile.id} className="card-luxury p-5 flex flex-wrap justify-between gap-4">
                <div className="text-sm">
                  <div className="font-display text-2xl font-semibold text-emerald-deep">{profile.businessName} <span className={`ml-2 rounded-sm border px-2 py-0.5 text-[10px] font-bold uppercase ${statusColor(profile.status)}`}>{profile.status}</span></div>
                  <div className="text-xs text-charcoal-muted">{profile.contactName} • {profile.email} • GSTIN: {profile.gstin || 'None'} • Discount: {profile.discountPercent}% • MOQ: {profile.minOrderQuantity}</div>
                  {documents.length > 0 && (
                    <div className="mt-2 flex gap-2 text-xs">{documents.map((d) => <a key={d.id} href={d.fileUrl} target="_blank" rel="noreferrer" className="text-maroon underline">{d.docType}: {d.fileName}</a>)}</div>
                  )}
                </div>
                <div className="flex gap-2 items-center">
                  <button onClick={async () => { await api.post(`/admin/wholesale/${profile.id}/review`, { status: 'APPROVED', discountPercent: 5, minOrderQuantity: 5, reviewNotes: 'Approved' }); qc.invalidateQueries({ queryKey: ['adm-ws'] }); toast('Approved wholesale partner.', 'success'); }} className="btn-emerald text-xs py-2">Approve (5%)</button>
                  <button onClick={async () => { await api.post(`/admin/wholesale/${profile.id}/review`, { status: 'REJECTED', reviewNotes: 'Incomplete docs' }); qc.invalidateQueries({ queryKey: ['adm-ws'] }); toast('Rejected.', 'info'); }} className="btn-outline-dark text-xs py-2 text-maroon border-maroon">Reject</button>
                </div>
              </div>
            ))}
          </div>
        )}

        {tab === 'coupons' && (
          <div className="space-y-6">
            <h1 className="font-display text-4xl text-emerald-deep">Coupons</h1>
            <form onSubmit={async (e) => { e.preventDefault(); await api.post('/admin/coupons', { ...couponForm, discountValue: Number(couponForm.discountValue), minOrderAmount: Number(couponForm.minOrderAmount), active: true }); qc.invalidateQueries({ queryKey: ['adm-coupons'] }); toast('Coupon created.', 'success'); }} className="card-luxury p-5 flex flex-wrap gap-3 items-end">
              <input required value={couponForm.code} onChange={(e) => setCouponForm({ ...couponForm, code: e.target.value })} placeholder="CODE" className="input-luxury w-36" />
              <select value={couponForm.discountType} onChange={(e) => setCouponForm({ ...couponForm, discountType: e.target.value })} className="input-luxury w-32"><option value="PERCENT">%</option><option value="FLAT">Flat ₹</option></select>
              <input type="number" required value={couponForm.discountValue} onChange={(e) => setCouponForm({ ...couponForm, discountValue: e.target.value })} placeholder="Value" className="input-luxury w-24" />
              <input type="number" value={couponForm.minOrderAmount} onChange={(e) => setCouponForm({ ...couponForm, minOrderAmount: e.target.value })} placeholder="Min ₹" className="input-luxury w-28" />
              <button type="submit" className="btn-emerald text-xs">Create</button>
            </form>
            <div className="card-luxury p-5 overflow-x-auto">
              <table className="w-full text-xs">
                <thead><tr className="border-b border-silver text-left uppercase"><th className="py-2">Code</th><th>Type</th><th>Value</th><th>Min Order</th><th>Used</th><th>Active</th></tr></thead>
                <tbody>{coupons.map((c: { id: number; code: string; discountType: string; discountValue: number; minOrderAmount: number; usedCount: number; active: boolean; isDemo: boolean }) => (
                  <tr key={c.id} className="border-b border-silver/40"><td className="py-2 font-bold">{c.code} {c.isDemo && <span className="badge-demo ml-1">DEMO</span>}</td><td>{c.discountType}</td><td>{c.discountValue}</td><td>{formatINR(c.minOrderAmount)}</td><td>{c.usedCount}</td><td><button onClick={async () => { await api.put(`/admin/coupons/${c.id}/toggle`); qc.invalidateQueries({ queryKey: ['adm-coupons'] }); }} className="underline text-emerald-deep">{c.active ? 'Active' : 'Inactive'}</button></td></tr>
                ))}</tbody>
              </table>
            </div>
          </div>
        )}

        {tab === 'reviews' && (
          <div className="space-y-4">
            <h1 className="font-display text-4xl text-emerald-deep">Review Moderation</h1>
            {reviews.length === 0 ? <p className="text-sm text-charcoal-muted">No reviews submitted yet.</p> : reviews.map((r: { id: number; authorName: string; rating: number; comment: string; approved: boolean }) => (
              <div key={r.id} className="card-luxury p-4 flex justify-between items-center text-sm">
                <div><strong>{r.authorName}</strong> ({r.rating}★) — {r.comment}</div>
                <button onClick={async () => { await api.post(`/admin/reviews/${r.id}/approve`, { approved: !r.approved }); qc.invalidateQueries({ queryKey: ['adm-reviews'] }); }} className="btn-outline-dark text-xs py-1.5">{r.approved ? 'Unpublish' : 'Approve'}</button>
              </div>
            ))}
          </div>
        )}

        {tab === 'reports' && (
          <div className="space-y-6">
            <h1 className="font-display text-4xl text-emerald-deep">Reports & Exports (CSV / Excel)</h1>
            <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
              {['sales', 'stock', 'payments', 'shipping'].map((type) => (
                <div key={type} className="card-luxury p-6 space-y-4">
                  <h2 className="font-display text-2xl capitalize text-emerald-deep">{type} Report</h2>
                  <div className="flex gap-2">
                    <button onClick={() => downloadReport(type, 'csv')} className="btn-outline-dark text-xs py-2 flex-1">CSV</button>
                    <button onClick={() => downloadReport(type, 'xlsx')} className="btn-emerald text-xs py-2 flex-1">Excel</button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {tab === 'notifications' && (
          <div className="space-y-4">
            <h1 className="font-display text-4xl text-emerald-deep">Notification Outbox</h1>
            <div className="card-luxury p-5 overflow-x-auto">
              <table className="w-full text-xs">
                <thead><tr className="border-b border-silver text-left uppercase"><th className="py-2">Channel</th><th>Mode</th><th>Event</th><th>Recipient</th><th>Status</th><th>Time</th></tr></thead>
                <tbody>{notifs.map((n: { id: number; channel: string; mode: string; eventType: string; recipient: string; status: string; createdAt: string }) => (
                  <tr key={n.id} className="border-b border-silver/40"><td className="py-2">{n.channel}</td><td><span className={`rounded-sm border px-1.5 py-0.5 text-[10px] ${statusColor(n.mode)}`}>{n.mode}</span></td><td>{n.eventType}</td><td>{n.recipient}</td><td>{n.status}</td><td>{formatDate(n.createdAt)}</td></tr>
                ))}</tbody>
              </table>
            </div>
          </div>
        )}

        {tab === 'settings' && (
          <div className="space-y-4 max-w-3xl">
            <h1 className="font-display text-4xl text-emerald-deep">Store & GST Settings</h1>
            <div className="card-luxury p-6 space-y-3">
              {settings.map((s: { settingKey: string; settingValue: string; description: string }) => (
                <div key={s.settingKey} className="grid sm:grid-cols-3 gap-2 items-center text-xs">
                  <div><div className="font-mono font-semibold text-emerald-deep">{s.settingKey}</div><div className="text-charcoal-muted">{s.description}</div></div>
                  <input className="input-luxury sm:col-span-2" value={settingsDraft[s.settingKey] ?? s.settingValue} onChange={(e) => setSettingsDraft({ ...settingsDraft, [s.settingKey]: e.target.value })} />
                </div>
              ))}
              <button onClick={async () => { try { await api.put('/admin/settings', settingsDraft); toast('Settings saved.', 'success'); qc.invalidateQueries({ queryKey: ['adm-settings'] }); } catch (err) { toast(apiErrorMessage(err), 'error'); } }} className="btn-emerald text-xs mt-4">Save Settings</button>
            </div>
          </div>
        )}

        {tab === 'audit' && (
          <div className="space-y-4">
            <h1 className="font-display text-4xl text-emerald-deep">Audit Logs</h1>
            <div className="card-luxury p-5 overflow-x-auto">
              <table className="w-full text-xs">
                <thead><tr className="border-b border-silver text-left uppercase"><th className="py-2">Time</th><th>Actor</th><th>Action</th><th>Entity</th><th>Details</th></tr></thead>
                <tbody>{auditLogs.map((a: { id: number; createdAt: string; actorEmail: string; action: string; entityType: string; entityId: string; details: string }) => (
                  <tr key={a.id} className="border-b border-silver/40"><td className="py-2">{formatDate(a.createdAt)}</td><td>{a.actorEmail}</td><td className="font-semibold text-emerald-deep">{a.action}</td><td>{a.entityType}:{a.entityId}</td><td>{a.details}</td></tr>
                ))}</tbody>
              </table>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
