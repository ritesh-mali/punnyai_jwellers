import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Trash2, Plus, Minus, Tag, ArrowRight, ShoppingBag } from 'lucide-react';
import { api, apiErrorMessage, getGuestSessionToken } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { formatINR } from '@/lib/format';

export function CartPage() {
  const { user } = useAuthStore();
  const { toast } = useUIStore();
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [couponInput, setCouponInput] = useState('');

  const { data: cart, isLoading } = useQuery({
    queryKey: ['cart', user?.id ?? 'guest'],
    queryFn: () => user
      ? api.get('/cart').then((r) => r.data)
      : api.get(`/cart/guest/${getGuestSessionToken()}`).then((r) => r.data),
  });

  const updateQty = async (id: number, quantity: number) => {
    try {
      await api.put(`/cart/items/${id}`, { quantity });
      qc.invalidateQueries({ queryKey: ['cart'] });
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const remove = async (id: number) => {
    try {
      if (user) await api.delete(`/cart/items/${id}`);
      else await api.delete(`/cart/guest/${getGuestSessionToken()}/items/${id}`);
      qc.invalidateQueries({ queryKey: ['cart'] });
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const applyCoupon = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return toast('Please sign in to apply a coupon code.', 'info');
    try {
      await api.post('/cart/coupon', { code: couponInput.trim() });
      qc.invalidateQueries({ queryKey: ['cart'] });
      toast('Coupon applied successfully.', 'success');
      setCouponInput('');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const removeCoupon = async () => {
    await api.delete('/cart/coupon');
    qc.invalidateQueries({ queryKey: ['cart'] });
  };

  if (isLoading) return <div className="mx-auto max-w-6xl px-4 py-12"><div className="h-64 skeleton" /></div>;

  const items = cart?.items ?? [];

  return (
    <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-12">
      <h1 className="font-display text-4xl sm:text-5xl font-semibold text-emerald-deep mb-8">Shopping Bag</h1>

      {items.length === 0 ? (
        <div className="card-luxury p-16 text-center">
          <ShoppingBag className="mx-auto h-12 w-12 text-silver-muted mb-3" />
          <p className="font-display text-3xl text-emerald-deep">Your bag is currently empty</p>
          <p className="text-sm text-charcoal-muted mt-2 mb-6">Discover sterling chains, ghungroo payals, rings, and sacred pooja silver.</p>
          <Link to="/shop" className="btn-emerald">Continue Shopping</Link>
        </div>
      ) : (
        <div className="grid lg:grid-cols-12 gap-8">
          <div className="lg:col-span-8 space-y-4">
            {items.map((item: {
              id: number; slug: string; name: string; sku: string; purityLabel: string; hallmark: string;
              variantLabel?: string; quantity: number; unitPrice: number; lineTotal: number; isDemo?: boolean; wholesaleMoq?: number;
            }) => (
              <div key={item.id} className="card-luxury p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2">
                    <Link to={`/product/${item.slug}`} className="font-display text-2xl font-semibold text-emerald-deep hover:text-maroon">{item.name}</Link>
                    {item.isDemo && <span className="badge-demo">DEMO</span>}
                  </div>
                  <div className="text-xs text-charcoal-muted mt-1">
                    SKU: {item.sku} • {item.purityLabel} • {item.hallmark}
                    {item.variantLabel && ` • ${item.variantLabel}`}
                  </div>
                  {cart.isWholesale && <div className="text-xs text-maroon mt-1">Wholesale MOQ: {item.wholesaleMoq} units</div>}
                </div>
                <div className="flex items-center gap-4">
                  {user ? (
                    <div className="flex items-center border border-silver rounded-sm bg-white">
                      <button onClick={() => updateQty(item.id, item.quantity - 1)} className="px-3 py-1.5 hover:bg-ivory"><Minus className="h-3.5 w-3.5" /></button>
                      <span className="px-3.5 text-sm font-semibold tabular-nums">{item.quantity}</span>
                      <button onClick={() => updateQty(item.id, item.quantity + 1)} className="px-3 py-1.5 hover:bg-ivory"><Plus className="h-3.5 w-3.5" /></button>
                    </div>
                  ) : (
                    <span className="text-sm font-medium">Qty: {item.quantity}</span>
                  )}
                  <div className="text-right min-w-[100px]">
                    <div className="text-sm font-bold text-emerald-deep tabular-nums">{formatINR(item.lineTotal)}</div>
                    <div className="text-[11px] text-charcoal-muted tabular-nums">{formatINR(item.unitPrice)} each</div>
                  </div>
                  <button onClick={() => remove(item.id)} className="text-charcoal-muted hover:text-maroon" aria-label="Remove"><Trash2 className="h-4 w-4" /></button>
                </div>
              </div>
            ))}
          </div>

          <div className="lg:col-span-4 space-y-4">
            <div className="card-luxury p-6 space-y-4">
              <h2 className="font-display text-2xl font-semibold text-emerald-deep">Order Summary</h2>
              {cart.couponCode ? (
                <div className="flex items-center justify-between rounded-sm bg-emerald-deep/10 px-3 py-2 text-xs text-emerald-deep font-semibold">
                  <span className="flex items-center gap-1.5"><Tag className="h-3.5 w-3.5" /> {cart.couponCode} applied</span>
                  <button onClick={removeCoupon} className="text-maroon hover:underline">Remove</button>
                </div>
              ) : (
                <form onSubmit={applyCoupon} className="flex gap-2">
                  <input value={couponInput} onChange={(e) => setCouponInput(e.target.value)} placeholder="Coupon (e.g. DEMOSILVER10)" className="input-luxury text-xs" />
                  <button type="submit" className="btn-outline-dark text-xs py-2 shrink-0">Apply</button>
                </form>
              )}
              <div className="space-y-2 text-sm border-t border-silver/60 pt-3">
                <div className="flex justify-between"><span>Subtotal (pre-tax)</span><span className="tabular-nums">{formatINR(cart.subtotal)}</span></div>
                {Number(cart.discount) > 0 && <div className="flex justify-between text-maroon"><span>Coupon Discount</span><span className="tabular-nums">-{formatINR(cart.discount)}</span></div>}
                <div className="flex justify-between"><span>GST</span><span className="tabular-nums">{formatINR(cart.tax)}</span></div>
                <div className="flex justify-between"><span>Shipping</span><span className="tabular-nums">{Number(cart.shipping) === 0 ? 'FREE' : formatINR(cart.shipping)}</span></div>
                <div className="flex justify-between border-t border-silver pt-3 text-base font-bold text-emerald-deep">
                  <span>Grand Total</span><span className="tabular-nums">{formatINR(cart.total)}</span>
                </div>
              </div>
              <button onClick={() => navigate(user ? '/checkout' : '/login?next=/checkout')} className="btn-emerald w-full">
                Proceed to Checkout <ArrowRight className="h-4 w-4" />
              </button>
              <p className="text-[11px] text-charcoal-muted text-center">
                Prices, coupons, tax, and stock are revalidated server-side on order placement.
              </p>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
