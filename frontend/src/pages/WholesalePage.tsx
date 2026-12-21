import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Building2, Upload, ShieldCheck } from 'lucide-react';
import { api, apiErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { statusColor } from '@/lib/format';

export function WholesalePage() {
  const { user } = useAuthStore();
  const { toast } = useUIStore();
  const [submittedId, setSubmittedId] = useState<number | null>(null);
  const [docType, setDocType] = useState('GST_CERTIFICATE');
  const [form, setForm] = useState({
    businessName: '', contactName: user?.fullName || '', email: user?.email || '', phone: user?.phone || '',
    gstin: '', pan: '', businessAddress: '', city: '', state: 'Maharashtra', pincode: '', estimatedMonthlyVolume: '', notes: '',
  });

  const { data: myWs } = useQuery({
    queryKey: ['wholesale-me', user?.id],
    queryFn: () => api.get('/wholesale/me').then((r) => r.data),
    enabled: !!user,
  });

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const { data } = await api.post('/wholesale/enquiry', form);
      setSubmittedId(data.id);
      toast(data.message, 'success');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const uploadDoc = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    const targetId = submittedId || myWs?.profile?.id;
    if (!file || !targetId) return;
    const fd = new FormData();
    fd.append('docType', docType);
    fd.append('file', file);
    try {
      await api.post(`/wholesale/enquiry/${targetId}/documents`, fd, { headers: { 'Content-Type': 'multipart/form-data' } });
      toast('Document uploaded successfully.', 'success');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  return (
    <div className="bg-ivory">
      <section className="bg-emerald-hero text-ivory py-16 px-4">
        <div className="mx-auto max-w-5xl text-center">
          <Building2 className="mx-auto h-10 w-10 text-gold mb-3" />
          <h1 className="font-display text-4xl sm:text-6xl font-semibold">Wholesale Partnership Across India</h1>
          <p className="mt-4 text-sm sm:text-base text-silver/85 max-w-2xl mx-auto">
            Register your jewellery showroom or boutique with GSTIN & business documents. Approved partners unlock private wholesale making charges, MOQ ordering, tier discounts, and GST invoicing.
          </p>
        </div>
      </section>

      <div className="mx-auto max-w-5xl px-4 py-12 grid lg:grid-cols-12 gap-8">
        <div className="lg:col-span-7">
          {myWs?.enrolled ? (
            <div className="card-luxury p-8 space-y-4">
              <div className="flex items-center justify-between">
                <h2 className="font-display text-3xl text-emerald-deep">{myWs.profile.businessName}</h2>
                <span className={`rounded-sm border px-2.5 py-1 text-xs font-bold uppercase ${statusColor(myWs.profile.status)}`}>{myWs.profile.status}</span>
              </div>
              <p className="text-sm text-charcoal-soft">
                Contact: {myWs.profile.contactName} • GSTIN: {myWs.profile.gstin || 'Not provided'}
              </p>
              <div className="grid grid-cols-2 gap-4 text-sm bg-ivory p-4 rounded-sm">
                <div><span className="text-xs text-charcoal-muted">Tier Discount</span><div className="font-bold text-emerald-deep">{myWs.profile.discountPercent}%</div></div>
                <div><span className="text-xs text-charcoal-muted">Default MOQ</span><div className="font-bold text-emerald-deep">{myWs.profile.minOrderQuantity} units</div></div>
              </div>
              <div className="pt-2">
                <label className="block text-xs font-semibold uppercase text-emerald-deep mb-2">Upload Additional Verification Document (PDF/JPG/PNG)</label>
                <div className="flex gap-2">
                  <select value={docType} onChange={(e) => setDocType(e.target.value)} className="input-luxury w-auto text-xs">
                    <option value="GST_CERTIFICATE">GST Certificate</option>
                    <option value="PAN_CARD">PAN Card</option>
                    <option value="SHOP_LICENSE">Shop License</option>
                  </select>
                  <label className="btn-outline-dark text-xs py-2 cursor-pointer"><Upload className="h-3.5 w-3.5" /> Choose File<input type="file" onChange={uploadDoc} className="hidden" /></label>
                </div>
              </div>
            </div>
          ) : (
            <form onSubmit={submit} className="card-luxury p-6 sm:p-8 space-y-4">
              <h2 className="font-display text-3xl text-emerald-deep">Trade Application Form</h2>
              <div className="grid sm:grid-cols-2 gap-3">
                <input required value={form.businessName} onChange={(e) => setForm({ ...form, businessName: e.target.value })} placeholder="Business / Showroom Name *" className="input-luxury" />
                <input required value={form.contactName} onChange={(e) => setForm({ ...form, contactName: e.target.value })} placeholder="Contact Person *" className="input-luxury" />
                <input type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="Business Email *" className="input-luxury" />
                <input required value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} placeholder="Phone Number *" className="input-luxury" />
                <input value={form.gstin} onChange={(e) => setForm({ ...form, gstin: e.target.value })} placeholder="GSTIN (optional)" className="input-luxury" />
                <input value={form.pan} onChange={(e) => setForm({ ...form, pan: e.target.value })} placeholder="PAN (optional)" className="input-luxury" />
                <input value={form.businessAddress} onChange={(e) => setForm({ ...form, businessAddress: e.target.value })} placeholder="Business Address" className="input-luxury sm:col-span-2" />
                <input value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} placeholder="City" className="input-luxury" />
                <input value={form.state} onChange={(e) => setForm({ ...form, state: e.target.value })} placeholder="State" className="input-luxury" />
                <input value={form.pincode} onChange={(e) => setForm({ ...form, pincode: e.target.value })} placeholder="Pincode" className="input-luxury" />
                <input value={form.estimatedMonthlyVolume} onChange={(e) => setForm({ ...form, estimatedMonthlyVolume: e.target.value })} placeholder="Estimated Monthly Volume (e.g. 5 kg)" className="input-luxury" />
              </div>
              <textarea rows={3} value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} placeholder="Tell us about your retail store or requirements..." className="input-luxury" />
              <button type="submit" className="btn-emerald w-full">Submit Wholesale Enquiry</button>

              {submittedId && (
                <div className="rounded-sm border border-gold bg-emerald-deep/5 p-4 space-y-2">
                  <div className="text-sm font-semibold text-emerald-deep">Enquiry #{submittedId} submitted! Upload documents below:</div>
                  <div className="flex flex-wrap gap-2">
                    <select value={docType} onChange={(e) => setDocType(e.target.value)} className="input-luxury w-auto text-xs">
                      <option value="GST_CERTIFICATE">GST Certificate</option>
                      <option value="PAN_CARD">PAN Card</option>
                      <option value="SHOP_LICENSE">Shop License</option>
                    </select>
                    <label className="btn-outline-dark text-xs py-2 cursor-pointer"><Upload className="h-3.5 w-3.5" /> Upload PDF/JPG/PNG<input type="file" onChange={uploadDoc} className="hidden" /></label>
                  </div>
                </div>
              )}
            </form>
          )}
        </div>

        <div className="lg:col-span-5 space-y-4">
          <div className="card-luxury p-6 space-y-3">
            <ShieldCheck className="h-6 w-6 text-emerald-deep" />
            <h3 className="font-display text-2xl text-emerald-deep">Partner Benefits</h3>
            <ul className="space-y-2 text-sm text-charcoal-soft list-disc pl-5">
              <li>Separate server-side wholesale making & wastage pricing</li>
              <li>Additional tier discount configured upon admin approval</li>
              <li>MOQ validation per SKU to protect trade pricing</li>
              <li>Immutable silver-rate snapshot per invoice</li>
              <li>Pan-India insured courier dispatch with tracking</li>
            </ul>
          </div>
        </div>
      </div>
    </div>
  );
}
