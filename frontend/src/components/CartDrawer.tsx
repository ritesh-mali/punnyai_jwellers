import { AnimatePresence, motion } from 'framer-motion';
import { X, ShoppingBag, Trash2, Plus, Minus, ArrowRight, CheckCircle2, AlertCircle, Info } from 'lucide-react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router-dom';
import { api, apiErrorMessage, getGuestSessionToken } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { formatINR } from '@/lib/format';

export function CartDrawer() {
  const { cartOpen, setCartOpen, toast } = useUIStore();
  const { user } = useAuthStore();
  const qc = useQueryClient();
  const navigate = useNavigate();

  const { data: cart } = useQuery({
    queryKey: ['cart', user?.id ?? 'guest'],
    queryFn: () => user
      ? api.get('/cart').then((r) => r.data)
      : api.get(`/cart/guest/${getGuestSessionToken()}`).then((r) => r.data),
    enabled: cartOpen || !!user,
  });

  const updateQty = async (itemId: number, quantity: number) => {
    try {
      if (user) {
        await api.put(`/cart/items/${itemId}`, { quantity });
      } else if (quantity <= 0) {
        await api.delete(`/cart/guest/${getGuestSessionToken()}/items/${itemId}`);
      }
      qc.invalidateQueries({ queryKey: ['cart'] });
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const remove = async (itemId: number) => {
    try {
      if (user) await api.delete(`/cart/items/${itemId}`);
      else await api.delete(`/cart/guest/${getGuestSessionToken()}/items/${itemId}`);
      qc.invalidateQueries({ queryKey: ['cart'] });
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  return (
    <AnimatePresence>
      {cartOpen && (
        <>
          <motion.div
            initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}
            onClick={() => setCartOpen(false)}
            className="fixed inset-0 z-50 bg-emerald-dark/60 backdrop-blur-sm"
          />
          <motion.aside
            initial={{ x: '100%' }} animate={{ x: 0 }} exit={{ x: '100%' }}
            transition={{ type: 'spring', stiffness: 320, damping: 32 }}
            className="fixed bottom-0 right-0 top-0 z-50 flex w-full max-w-md flex-col bg-ivory shadow-2xl border-l border-gold/30"
          >
            <div className="flex items-center justify-between bg-emerald-deep px-6 py-4 text-ivory">
              <div className="flex items-center gap-2">
                <ShoppingBag className="h-5 w-5 text-gold" />
                <h3 className="font-display text-xl tracking-wide">Your Bag ({cart?.itemCount ?? 0})</h3>
              </div>
              <button onClick={() => setCartOpen(false)} className="text-silver hover:text-gold" aria-label="Close bag">
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
              {(!cart || !cart.items || cart.items.length === 0) ? (
                <div className="py-16 text-center">
                  <ShoppingBag className="mx-auto h-10 w-10 text-silver-muted mb-3" />
                  <p className="font-display text-2xl text-emerald-deep">Your silver bag is empty</p>
                  <p className="text-sm text-charcoal-muted mt-1 mb-6">Explore handcrafted chains, payals, rings, and pooja articles.</p>
                  <Link to="/shop" onClick={() => setCartOpen(false)} className="btn-emerald">Browse Collection</Link>
                </div>
              ) : (
                cart.items.map((item: {
                  id: number; slug: string; name: string; purityLabel: string; variantLabel?: string;
                  quantity: number; unitPrice: number; lineTotal: number; isDemo?: boolean;
                }) => (
                  <div key={item.id} className="card-luxury p-4 flex gap-3.5">
                    <div className="flex-1">
                      <div className="flex items-start justify-between gap-2">
                        <Link to={`/product/${item.slug}`} onClick={() => setCartOpen(false)} className="font-display text-lg font-semibold text-emerald-deep hover:text-maroon leading-tight">
                          {item.name}
                        </Link>
                        <button onClick={() => remove(item.id)} className="text-charcoal-muted hover:text-maroon" aria-label="Remove item">
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                      <div className="mt-1 flex flex-wrap items-center gap-1.5 text-xs text-charcoal-muted">
                        <span>{item.purityLabel}</span>
                        {item.variantLabel && <span>• {item.variantLabel}</span>}
                        {item.isDemo && <span className="badge-demo">DEMO</span>}
                      </div>
                      <div className="mt-3 flex items-center justify-between">
                        {user ? (
                          <div className="inline-flex items-center border border-silver rounded-sm bg-white">
                            <button onClick={() => updateQty(item.id, item.quantity - 1)} className="px-2 py-1 hover:bg-ivory"><Minus className="h-3 w-3" /></button>
                            <span className="px-3 text-xs font-semibold tabular-nums">{item.quantity}</span>
                            <button onClick={() => updateQty(item.id, item.quantity + 1)} className="px-2 py-1 hover:bg-ivory"><Plus className="h-3 w-3" /></button>
                          </div>
                        ) : (
                          <span className="text-xs text-charcoal-muted">Qty: {item.quantity}</span>
                        )}
                        <span className="text-sm font-semibold text-emerald-deep tabular-nums">{formatINR(item.lineTotal)}</span>
                      </div>
                    </div>
                  </div>
                ))
              )}
            </div>

            {cart && cart.items && cart.items.length > 0 && (
              <div className="border-t border-silver bg-white px-6 py-5 space-y-3">
                <div className="space-y-1.5 text-sm">
                  <div className="flex justify-between text-charcoal-soft"><span>Subtotal</span><span className="tabular-nums">{formatINR(cart.subtotal)}</span></div>
                  {Number(cart.discount) > 0 && (
                    <div className="flex justify-between text-maroon"><span>Discount ({cart.couponCode})</span><span className="tabular-nums">-{formatINR(cart.discount)}</span></div>
                  )}
                  <div className="flex justify-between text-charcoal-soft"><span>GST</span><span className="tabular-nums">{formatINR(cart.tax)}</span></div>
                  <div className="flex justify-between text-charcoal-soft"><span>Shipping</span><span className="tabular-nums">{Number(cart.shipping) === 0 ? 'FREE' : formatINR(cart.shipping)}</span></div>
                  <div className="flex justify-between border-t border-silver pt-2 font-semibold text-base text-emerald-deep">
                    <span>Total</span><span className="tabular-nums">{formatINR(cart.total)}</span>
                  </div>
                </div>
                <div className="grid grid-cols-2 gap-2.5 pt-1">
                  <Link to="/cart" onClick={() => setCartOpen(false)} className="btn-outline-dark text-xs py-2.5">View Bag</Link>
                  <button
                    onClick={() => { setCartOpen(false); navigate(user ? '/checkout' : '/login?next=/checkout'); }}
                    className="btn-emerald text-xs py-2.5"
                  >
                    Checkout <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            )}
          </motion.aside>
        </>
      )}
    </AnimatePresence>
  );
}

export function ToastHost() {
  const { toasts, dismissToast } = useUIStore();
  return (
    <div className="fixed right-4 top-24 z-[100] flex flex-col gap-2 max-w-sm w-full pointer-events-none">
      <AnimatePresence>
        {toasts.map((t) => (
          <motion.div
            key={t.id}
            initial={{ opacity: 0, y: -12, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -12, scale: 0.96 }}
            className={`pointer-events-auto flex items-start gap-2.5 rounded-sm border px-4 py-3 text-sm shadow-luxury ${
              t.type === 'success' ? 'bg-emerald-deep text-ivory border-gold/50'
              : t.type === 'error' ? 'bg-maroon text-ivory border-maroon-dark'
              : 'bg-white text-charcoal border-silver'
            }`}
          >
            {t.type === 'success' ? <CheckCircle2 className="h-4 w-4 text-gold shrink-0 mt-0.5" />
              : t.type === 'error' ? <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
              : <Info className="h-4 w-4 text-emerald-deep shrink-0 mt-0.5" />}
            <span className="flex-1 leading-snug">{t.message}</span>
            <button onClick={() => dismissToast(t.id)} className="opacity-70 hover:opacity-100"><X className="h-4 w-4" /></button>
          </motion.div>
        ))}
      </AnimatePresence>
    </div>
  );
}
