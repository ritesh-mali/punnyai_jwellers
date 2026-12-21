import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { api, apiErrorMessage } from '@/lib/api';
import { useUIStore } from '@/store/useUIStore';
import { ProductCard, type ProductCardData } from '@/components/ProductCard';

export function CollectionsPage() {
  const { data: cols = [] } = useQuery({ queryKey: ['collections'], queryFn: () => api.get('/collections').then((r) => r.data) });
  return (
    <div className="mx-auto max-w-7xl px-4 py-14">
      <h1 className="font-display text-5xl text-emerald-deep mb-3">Signature Collections</h1>
      <p className="text-sm text-charcoal-muted mb-10">Curated silver narratives shaped for heritage occasions and modern daily wear.</p>
      <div className="grid md:grid-cols-3 gap-6">
        {cols.map((c: { id: number; name: string; slug: string; subtitle?: string; description?: string; isDemo?: boolean }) => (
          <Link key={c.id} to={`/collections/${c.slug}`} className="card-luxury p-8 bg-emerald-hero text-ivory hover:border-gold transition">
            <div className="flex justify-between items-center mb-8">
              <span className="text-xs uppercase tracking-[0.22em] text-gold">Collection</span>
              {c.isDemo && <span className="badge-demo">DEMO</span>}
            </div>
            <h2 className="font-display text-3xl font-semibold">{c.name}</h2>
            <p className="mt-2 text-sm text-silver/85">{c.subtitle || c.description}</p>
            <div className="mt-6 text-xs font-semibold uppercase tracking-wider text-gold">Explore →</div>
          </Link>
        ))}
      </div>
    </div>
  );
}

export function CollectionDetailPage() {
  const { slug } = useParams();
  const { data } = useQuery({
    queryKey: ['collection', slug],
    queryFn: () => api.get(`/collections/${slug}`).then((r) => r.data),
    enabled: !!slug,
  });
  if (!data) return <div className="mx-auto max-w-7xl px-4 py-12"><div className="h-64 skeleton" /></div>;
  return (
    <div className="mx-auto max-w-7xl px-4 py-12">
      <h1 className="font-display text-5xl text-emerald-deep">{data.collection.name}</h1>
      <p className="text-sm text-charcoal-muted mt-2 mb-10">{data.collection.description}</p>
      <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-6">
        {data.products.map((p: ProductCardData) => <ProductCard key={p.id} product={p} />)}
      </div>
    </div>
  );
}

export function AboutPage() {
  return (
    <div className="mx-auto max-w-4xl px-4 py-16 space-y-6">
      <span className="text-xs font-semibold uppercase tracking-[0.22em] text-maroon">Our Story</span>
      <h1 className="font-display text-5xl text-emerald-deep">Crafted in Silver. Made for Generations.</h1>
      <p className="text-base text-charcoal-soft leading-relaxed">
        PUNNYAI JEWELERS blends Indian silversmithing heritage with radical digital transparency. Every product records its explicit silver purity, hallmark status, net and gross weight, making charges, and wastage — priced dynamically against the live 999 silver rate per gram.
      </p>
      <p className="text-base text-charcoal-soft leading-relaxed">
        We serve both individual families seeking heirloom jewellery or sacred pooja articles, and wholesale partners across India requiring GST-compliant invoicing and dependable inventory.
      </p>
    </div>
  );
}

export function ContactPage() {
  const { toast } = useUIStore();
  const [form, setForm] = useState({ name: '', email: '', phone: '', subject: '', message: '' });
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const { data } = await api.post('/contact', form);
      toast(data.message, 'success');
      setForm({ name: '', email: '', phone: '', subject: '', message: '' });
    } catch (err) { toast(apiErrorMessage(err), 'error'); }
  };
  return (
    <div className="mx-auto max-w-3xl px-4 py-14">
      <h1 className="font-display text-5xl text-emerald-deep mb-2">Contact Our Atelier</h1>
      <p className="text-sm text-charcoal-muted mb-8">Send an enquiry regarding retail orders, custom silverwork, or wholesale supply.</p>
      <form onSubmit={submit} className="card-luxury p-8 space-y-4">
        <div className="grid sm:grid-cols-2 gap-3">
          <input required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Full Name" className="input-luxury" />
          <input type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="Email Address" className="input-luxury" />
        </div>
        <div className="grid sm:grid-cols-2 gap-3">
          <input value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} placeholder="Phone (optional)" className="input-luxury" />
          <input value={form.subject} onChange={(e) => setForm({ ...form, subject: e.target.value })} placeholder="Subject" className="input-luxury" />
        </div>
        <textarea required rows={5} value={form.message} onChange={(e) => setForm({ ...form, message: e.target.value })} placeholder="How may we assist you?" className="input-luxury" />
        <button type="submit" className="btn-emerald w-full">Send Enquiry</button>
      </form>
    </div>
  );
}

export function LegalPage({ title, sections }: { title: string; sections: { heading: string; body: string }[] }) {
  return (
    <div className="mx-auto max-w-4xl px-4 py-14 space-y-6">
      <h1 className="font-display text-5xl text-emerald-deep">{title}</h1>
      <p className="text-xs text-maroon font-medium">Review and finalize legal terms with counsel before going live with real transactions.</p>
      {sections.map((s) => (
        <section key={s.heading} className="card-luxury p-6">
          <h2 className="font-display text-2xl text-emerald-deep mb-2">{s.heading}</h2>
          <p className="text-sm text-charcoal-soft leading-relaxed">{s.body}</p>
        </section>
      ))}
    </div>
  );
}
