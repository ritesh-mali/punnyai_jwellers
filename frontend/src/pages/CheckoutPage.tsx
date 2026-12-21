import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ShieldCheck, CreditCard, Banknote, AlertTriangle } from 'lucide-react';
import { api, apiErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { formatINR } from '@/lib/format';

interface PendingPayment {
  orderNumber: string;
  providerOrderId: string;
  amount: number;
  mode: string;
  keyId: string;
  simulatedNotice?: string;
}

export function CheckoutPage() {
  const { user } = useAuthStore();
  const { toast } = useUIStore();
  const qc = useQueryClient();
  const navigate = useNavigate();

  const [paymentMethod, setPaymentMethod] = useState<'RAZORPAY' | 'COD'>('RAZORPAY');
  const [couponCode, setCouponCode] = useState('');
  const [notes, setNotes] = useState('');
  const [recipientName, setRecipientName] = useState(user?.fullName || '');
  const [phone, setPhone] = useState(user?.phone || '');
  const [line1, setLine1] = useState('');
  const [line2, setLine2] = useState('');
  const [city, setCity] = useState('');
  const [state, setState] = useState('Maharashtra');
  const [pincode, setPincode] = useState('');
  const [selectedAddressId, setSelectedAddressId] = useState<number | null>(null);
  const [placing, setPlacing] = useState(false);
  const [simModal, setSimModal] = useState<PendingPayment | null>(null);

  const { data: cart } = useQuery({ queryKey: ['cart', user?.id], queryFn: () => api.get('/cart').then((r) => r.data), enabled: !!user });
  const { data: addresses = [] } = useQuery({ queryKey: ['addresses'], queryFn: () => api.get('/account/addresses').then((r) => r.data), enabled: !!user });

  if (!user) {
    return (
      <div className="mx-auto max-w-lg px-4 py-20 text-center">
        <h1 className="font-display text-4xl text-emerald-deep">Please sign in to checkout</h1>
        <button onClick={() => navigate('/login?next=/checkout')} className="btn-emerald mt-6">Sign In</button>
      </div>
    );
  }

  const placeOrder = async (e: React.FormEvent) => {
    e.preventDefault();
    setPlacing(true);
    try {
      const payload = {
        addressId: selectedAddressId || undefined,
        recipientName, phone, line1, line2, city, state, pincode,
        paymentMethod,
        customerNotes: notes || undefined,
        couponCode: couponCode.trim() || undefined,
      };
      const { data } = await api.post('/orders/checkout', payload);
      qc.invalidateQueries({ queryKey: ['cart'] });
      if (paymentMethod === 'COD') {
        toast(`COD order ${data.order.orderNumber} confirmed!`, 'success');
        navigate(`/orders/${data.order.orderNumber}`);
        return;
      }
      if (data.payment?.mode === 'SIMULATED') {
        setSimModal({
          orderNumber: data.order.orderNumber,
          providerOrderId: data.payment.providerOrderId,
          amount: data.payment.amount,
          mode: data.payment.mode,
          keyId: data.payment.keyId,
          simulatedNotice: data.payment.simulatedNotice,
        });
      } else {
        toast('Razorpay order created. Complete checkout in Razorpay.', 'info');
        navigate(`/orders/${data.order.orderNumber}`);
      }
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    } finally {
      setPlacing(false);
    }
  };

  const confirmSimPayment = async (simulateSuccess: boolean) => {
    if (!simModal) return;
    try {
      await api.post('/payments/razorpay/verify', {
        providerOrderId: simModal.providerOrderId,
        simulateSuccess,
      });
      toast(simulateSuccess ? 'SIMULATED payment confirmed!' : 'SIMULATED payment marked failed.', simulateSuccess ? 'success' : 'error');
      const ordNum = simModal.orderNumber;
      setSimModal(null);
      navigate(`/orders/${ordNum}`);
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  return (
    <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-12">
      <h1 className="font-display text-4xl sm:text-5xl font-semibold text-emerald-deep mb-8">Secure Checkout</h1>

      <form onSubmit={placeOrder} className="grid lg:grid-cols-12 gap-8">
        <div className="lg:col-span-7 space-y-6">
          <div className="card-luxury p-6 space-y-4">
            <h2 className="font-display text-2xl font-semibold text-emerald-deep">1. Shipping Address</h2>
            {addresses.length > 0 && (
              <div className="grid sm:grid-cols-2 gap-3 mb-4">
                {addresses.map((a: { id: number; label: string; recipientName: string; line1: string; city: string; pincode: string }) => (
                  <button
                    type="button"
                    key={a.id}
                    onClick={() => setSelectedAddressId(selectedAddressId === a.id ? null : a.id)}
                    className={`text-left rounded-sm border p-3 text-xs ${selectedAddressId === a.id ? 'border-emerald-deep bg-emerald-deep/5' : 'border-silver'}`}
                  >
                    <div className="font-semibold text-emerald-deep">{a.label} — {a.recipientName}</div>
                    <div className="text-charcoal-muted mt-0.5">{a.line1}, {a.city} - {a.pincode}</div>
                  </button>
                ))}
              </div>
            )}
            {!selectedAddressId && (
              <div className="grid sm:grid-cols-2 gap-3">
                <input required value={recipientName} onChange={(e) => setRecipientName(e.target.value)} placeholder="Recipient Full Name" className="input-luxury" />
                <input required value={phone} onChange={(e) => setPhone(e.target.value)} placeholder="Phone Number" className="input-luxury" />
                <input required value={line1} onChange={(e) => setLine1(e.target.value)} placeholder="Address Line 1" className="input-luxury sm:col-span-2" />
                <input value={line2} onChange={(e) => setLine2(e.target.value)} placeholder="Landmark / Apartment (optional)" className="input-luxury sm:col-span-2" />
                <input required value={city} onChange={(e) => setCity(e.target.value)} placeholder="City" className="input-luxury" />
                <input required value={state} onChange={(e) => setState(e.target.value)} placeholder="State" className="input-luxury" />
                <input required value={pincode} onChange={(e) => setPincode(e.target.value)} maxLength={6} placeholder="6-digit Pincode" className="input-luxury" />
              </div>
            )}
          </div>

          <div className="card-luxury p-6 space-y-4">
            <h2 className="font-display text-2xl font-semibold text-emerald-deep">2. Payment Method</h2>
            <div className="grid sm:grid-cols-2 gap-3">
              <button type="button" onClick={() => setPaymentMethod('RAZORPAY')} className={`rounded-sm border p-4 text-left flex items-start gap-3 ${paymentMethod === 'RAZORPAY' ? 'border-emerald-deep bg-emerald-deep/5' : 'border-silver'}`}>
                <CreditCard className="h-5 w-5 text-emerald-deep mt-0.5" />
                <div>
                  <div className="text-sm font-semibold text-emerald-deep">Razorpay Online</div>
                  <div className="text-xs text-charcoal-muted">UPI, Cards, Netbanking (SIMULATED without keys)</div>
                </div>
              </button>
              <button type="button" onClick={() => setPaymentMethod('COD')} className={`rounded-sm border p-4 text-left flex items-start gap-3 ${paymentMethod === 'COD' ? 'border-emerald-deep bg-emerald-deep/5' : 'border-silver'}`}>
                <Banknote className="h-5 w-5 text-emerald-deep mt-0.5" />
                <div>
                  <div className="text-sm font-semibold text-emerald-deep">Cash on Delivery</div>
                  <div className="text-xs text-charcoal-muted">Pay upon delivery (separate COD path)</div>
                </div>
              </button>
            </div>
            <textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Order / engraving / delivery notes (optional)" className="input-luxury" />
          </div>
        </div>

        <div className="lg:col-span-5">
          <div className="card-luxury p-6 space-y-4 sticky top-28">
            <h2 className="font-display text-2xl font-semibold text-emerald-deep">Order Snapshot</h2>
            <div className="space-y-2 text-xs max-h-56 overflow-y-auto">
              {(cart?.items ?? []).map((it: { id: number; name: string; quantity: number; lineTotal: number }) => (
                <div key={it.id} className="flex justify-between border-b border-silver/50 pb-2">
                  <span>{it.name} × {it.quantity}</span>
                  <span className="font-semibold tabular-nums">{formatINR(it.lineTotal)}</span>
                </div>
              ))}
            </div>
            {!cart?.couponCode && (
              <input value={couponCode} onChange={(e) => setCouponCode(e.target.value)} placeholder="Have a coupon? (e.g. DEMOSILVER10)" className="input-luxury text-xs" />
            )}
            <div className="space-y-1.5 text-sm border-t border-silver pt-3">
              <div className="flex justify-between"><span>Subtotal</span><span className="tabular-nums">{formatINR(cart?.subtotal)}</span></div>
              {Number(cart?.discount ?? 0) > 0 && <div className="flex justify-between text-maroon"><span>Discount</span><span className="tabular-nums">-{formatINR(cart?.discount)}</span></div>}
              <div className="flex justify-between"><span>GST</span><span className="tabular-nums">{formatINR(cart?.tax)}</span></div>
              <div className="flex justify-between"><span>Shipping</span><span className="tabular-nums">{Number(cart?.shipping ?? 0) === 0 ? 'FREE' : formatINR(cart?.shipping)}</span></div>
              <div className="flex justify-between border-t border-silver pt-2 font-bold text-base text-emerald-deep"><span>Total Payable</span><span className="tabular-nums">{formatINR(cart?.total)}</span></div>
            </div>
            <button type="submit" disabled={placing || !cart?.items?.length} className="btn-emerald w-full">
              <ShieldCheck className="h-4 w-4" /> {placing ? 'Reserving stock...' : 'Place Order'}
            </button>
            <p className="text-[11px] text-charcoal-muted text-center">
              Stock is atomically reserved with a timed hold. Your price snapshot locks permanently once placed.
            </p>
          </div>
        </div>
      </form>

      {/* Clearly labeled SIMULATED Razorpay Modal */}
      {simModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-emerald-dark/75 p-4 backdrop-blur-sm">
          <div className="w-full max-w-md rounded-sm border border-gold bg-white p-6 shadow-2xl space-y-4">
            <div className="flex items-center justify-between">
              <span className="badge-simulated">SIMULATED RAZORPAY</span>
              <span className="text-xs font-mono text-charcoal-muted">{simModal.providerOrderId}</span>
            </div>
            <h3 className="font-display text-3xl text-emerald-deep">Confirm Test Payment</h3>
            <div className="rounded-sm bg-amber-50 border border-amber-300 p-3 text-xs text-amber-950 flex gap-2">
              <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5" />
              <span>{simModal.simulatedNotice || 'Razorpay keys are not set. No real money is charged.'}</span>
            </div>
            <div className="rounded-sm bg-ivory p-4 text-sm flex justify-between font-semibold text-emerald-deep">
              <span>Order {simModal.orderNumber}</span>
              <span className="tabular-nums">{formatINR(simModal.amount)}</span>
            </div>
            <div className="grid grid-cols-2 gap-3 pt-2">
              <button onClick={() => confirmSimPayment(false)} className="btn-outline-dark text-xs py-3 border-maroon text-maroon hover:bg-maroon hover:text-ivory">
                Simulate Failure
              </button>
              <button onClick={() => confirmSimPayment(true)} className="btn-emerald text-xs py-3">
                Simulate Payment Success
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
