import { lazy, Suspense } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion } from 'framer-motion';
import {
  ArrowRight, ShieldCheck, Scale, Award, Truck, Sparkles, Building2, CheckCircle2, Instagram, Star,
} from 'lucide-react';
import { api } from '@/lib/api';
import { useUIStore } from '@/store/useUIStore';
import { useT } from '@/lib/i18n';
import { ProductCard, ProductCardSkeleton, type ProductCardData } from '@/components/ProductCard';
import { formatINR } from '@/lib/format';

const Hero3DScene = lazy(() => import('@/three/Hero3DScene').then((m) => ({ default: m.Hero3DScene })));

const reveal = {
  initial: { opacity: 0, y: 24 },
  whileInView: { opacity: 1, y: 0 },
  viewport: { once: true, amount: 0.15 },
  transition: { duration: 0.65, ease: [0.22, 1, 0.36, 1] },
};

export function HomePage() {
  const { lang } = useUIStore();
  const t = useT(lang);

  const { data, isLoading } = useQuery({
    queryKey: ['storefront-home'],
    queryFn: () => api.get('/storefront/home').then((r) => r.data),
  });

  const categories = data?.categories ?? [];
  const featured: ProductCardData[] = data?.featured ?? [];
  const bestsellers: ProductCardData[] = data?.bestsellers ?? [];
  const newArrivals: ProductCardData[] = data?.newArrivals ?? [];
  const purities = data?.purities ?? [];
  const testimonials = data?.testimonials ?? [];
  const rate = data?.currentRate;

  return (
    <div className="bg-ivory">
      {/* 1. FULL-SCREEN EMERALD 3D HERO */}
      <section className="relative min-h-[88vh] flex items-center overflow-hidden bg-emerald-hero text-ivory">
        {/* Subtle decorative Indian arch grid glow */}
        <div className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_20%_80%,rgba(201,164,92,0.09),transparent_45%)]" />

        {/* Lazy-loaded procedural 3D silver jewellery cluster */}
        <div className="absolute inset-0 md:left-[18%] opacity-90">
          <Suspense fallback={null}>
            <Hero3DScene />
          </Suspense>
        </div>

        {/* Left gradient scrim so headline always stays ultra-crisp */}
        <div className="pointer-events-none absolute inset-0 bg-gradient-to-r from-emerald-dark/90 via-emerald-dark/55 to-transparent" />

        <div className="relative z-10 mx-auto w-full max-w-7xl px-4 sm:px-6 lg:px-8 py-20">
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.85, ease: [0.22, 1, 0.36, 1] }}
            className="max-w-xl"
          >
            <div className="inline-flex items-center gap-2 rounded-sm border border-gold/40 bg-emerald-dark/60 px-3 py-1 text-[11px] font-medium uppercase tracking-[0.22em] text-gold backdrop-blur-sm">
              <Sparkles className="h-3.5 w-3.5" /> {t.hero.eyebrow}
            </div>
            <h1 className="mt-6 font-display text-5xl sm:text-6xl lg:text-7xl font-semibold leading-[1.03] tracking-tight text-ivory">
              {t.hero.headline}
            </h1>
            <p className="mt-5 text-base sm:text-lg text-silver/90 leading-relaxed max-w-lg">
              {t.hero.subtitle}
            </p>
            <div className="mt-8 flex flex-col sm:flex-row gap-3.5">
              <Link to="/shop" className="btn-gold">
                {t.hero.ctaPrimary} <ArrowRight className="h-4 w-4" />
              </Link>
              <Link to="/wholesale" className="btn-outline-ivory">
                <Building2 className="h-4 w-4" /> {t.hero.ctaSecondary}
              </Link>
            </div>
            {rate && (
              <div className="mt-8 inline-flex items-center gap-3 border-t border-gold/30 pt-4 text-xs text-silver/85">
                <span>Live 999 Silver Base Rate:</span>
                <strong className="text-gold text-sm tabular-nums">{formatINR(rate.ratePerGram999)} / g</strong>
                {rate.isDemo && <span className="badge-demo">DEMO</span>}
              </div>
            )}
          </motion.div>
        </div>

        <Link
          to="/dev/models"
          className="hidden sm:inline-flex absolute bottom-6 right-8 z-10 items-center gap-2 rounded-sm border border-gold/35 bg-emerald-dark/70 px-3.5 py-2 text-[11px] uppercase tracking-widest text-gold backdrop-blur-sm hover:border-gold hover:bg-emerald-dark transition"
        >
          Inspect All 3D Models →
        </Link>
      </section>

      {/* 2. CATEGORIES */}
      <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-20">
        <motion.div {...reveal} className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-10">
          <div>
            <div className="text-xs font-semibold uppercase tracking-[0.24em] text-maroon">Curated Selections</div>
            <h2 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep">
              {t.sections.categories}
            </h2>
          </div>
          <Link to="/shop" className="text-sm font-semibold text-maroon hover:underline flex items-center gap-1">
            Explore All Pieces <ArrowRight className="h-4 w-4" />
          </Link>
        </motion.div>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 sm:gap-6">
          {categories.map((c: { id: number; name: string; slug: string; description?: string; isDemo?: boolean }) => (
            <Link
              key={c.id}
              to={`/category/${c.slug}`}
              className="group card-luxury p-5 sm:p-6 flex flex-col justify-between min-h-[155px] bg-white hover:bg-emerald-deep hover:text-ivory hover:border-gold/60 hover:-translate-y-1 transition-all duration-300"
            >
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-semibold uppercase tracking-[0.22em] text-maroon group-hover:text-gold">Category</span>
                {c.isDemo && <span className="badge-demo">DEMO</span>}
              </div>
              <div className="mt-6">
                <h3 className="font-display text-2xl font-semibold text-emerald-deep group-hover:text-ivory leading-tight">{c.name}</h3>
                <p className="mt-1 text-xs text-charcoal-muted group-hover:text-silver/80 line-clamp-2">{c.description}</p>
              </div>
            </Link>
          ))}
        </div>
      </section>

      <div className="mx-auto max-w-7xl px-4"><div className="gold-divider" /></div>

      {/* 3. FEATURED */}
      <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-20">
        <motion.div {...reveal} className="mb-10 flex items-end justify-between gap-4">
          <div>
            <div className="text-xs font-semibold uppercase tracking-[0.24em] text-maroon">Signature Pieces</div>
            <h2 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep">{t.sections.featured}</h2>
          </div>
          <Link to="/shop?featured=true" className="text-sm font-semibold text-maroon hover:underline">View all →</Link>
        </motion.div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
          {isLoading
            ? Array.from({ length: 4 }).map((_, i) => <ProductCardSkeleton key={i} />)
            : featured.slice(0, 4).map((p) => <ProductCard key={p.id} product={p} />)}
        </div>
      </section>

      {/* 4. BESTSELLERS */}
      <section className="bg-ivory-warm/70 border-y border-silver/50 py-20">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <motion.div {...reveal} className="mb-10 flex items-end justify-between gap-4">
            <div>
              <div className="text-xs font-semibold uppercase tracking-[0.24em] text-maroon">Most Loved</div>
              <h2 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep">{t.sections.bestsellers}</h2>
            </div>
            <Link to="/shop?bestseller=true" className="text-sm font-semibold text-maroon hover:underline">View all →</Link>
          </motion.div>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
            {isLoading
              ? Array.from({ length: 4 }).map((_, i) => <ProductCardSkeleton key={i} />)
              : bestsellers.slice(0, 4).map((p) => <ProductCard key={p.id} product={p} />)}
          </div>
        </div>
      </section>

      {/* 5. NEW ARRIVALS */}
      <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-20">
        <motion.div {...reveal} className="mb-10 flex items-end justify-between gap-4">
          <div>
            <div className="text-xs font-semibold uppercase tracking-[0.24em] text-maroon">Fresh from the Atelier</div>
            <h2 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep">{t.sections.newArrivals}</h2>
          </div>
          <Link to="/shop?isNew=true" className="text-sm font-semibold text-maroon hover:underline">View all →</Link>
        </motion.div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
          {isLoading
            ? Array.from({ length: 4 }).map((_, i) => <ProductCardSkeleton key={i} />)
            : newArrivals.slice(0, 4).map((p) => <ProductCard key={p.id} product={p} />)}
        </div>
      </section>

      {/* 6. WHY US */}
      <section className="bg-emerald-dark text-ivory py-20">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <motion.div {...reveal} className="text-center max-w-2xl mx-auto mb-14">
            <span className="text-xs font-semibold uppercase tracking-[0.25em] text-gold">Our Promise</span>
            <h2 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-ivory">{t.sections.whyUs}</h2>
          </motion.div>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
            {[
              { icon: ShieldCheck, title: 'Explicit Purity & Hallmark', desc: 'Every piece declares exact fineness, hallmark status, and verified HUID only when certified.' },
              { icon: Scale, title: 'Live Silver-Rate Pricing', desc: 'Server-computed breakdown: metal cost, making, wastage, GST, and immutable order snapshots.' },
              { icon: Award, title: 'Indian Karigar Heritage', desc: 'From ghungroo payals to temple necklaces and fine 999 pooja diyas built to last generations.' },
              { icon: Truck, title: 'Pan-India Insured Dispatch', desc: 'Retail and wholesale logistics powered by Shiprocket serviceability, AWB, and live tracking.' },
            ].map(({ icon: Icon, title, desc }) => (
              <div key={title} className="rounded-sm border border-gold/25 bg-emerald-deep/70 p-6">
                <Icon className="h-7 w-7 text-gold mb-4" />
                <h3 className="font-display text-2xl font-semibold text-ivory mb-2">{title}</h3>
                <p className="text-sm text-silver/80 leading-relaxed">{desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* 7. PURITY GUIDE */}
      <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-20">
        <motion.div {...reveal} className="grid lg:grid-cols-12 gap-12 items-start">
          <div className="lg:col-span-5">
            <span className="text-xs font-semibold uppercase tracking-[0.24em] text-maroon">Radical Transparency</span>
            <h2 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep">{t.sections.purityGuide}</h2>
            <p className="mt-4 text-sm text-charcoal-soft leading-relaxed">
              We never assume a default purity or hallmark. Every item carries its exact fineness value entered per SKU:
            </p>
            <div className="mt-5 rounded-sm border border-emerald-deep/20 bg-white p-4 text-xs text-charcoal font-mono">
              Metal Cost = Net Weight (g) × (Fineness ÷ 1000) × 999 Silver Rate/g
            </div>
          </div>
          <div className="lg:col-span-7 grid sm:grid-cols-2 gap-4">
            {purities.map((pu: { id: number; code: string; label: string; fineness: number; description?: string }) => (
              <div key={pu.id} className="card-luxury p-5 border-l-4 border-l-emerald-deep">
                <div className="flex items-baseline justify-between">
                  <h3 className="font-display text-2xl font-semibold text-emerald-deep">{pu.label}</h3>
                  <span className="text-xs font-bold text-maroon tabular-nums">{pu.fineness}/1000</span>
                </div>
                <p className="mt-2 text-xs text-charcoal-soft leading-relaxed">{pu.description}</p>
              </div>
            ))}
          </div>
        </motion.div>
      </section>

      {/* 8. CRAFTSMANSHIP */}
      <section className="bg-ivory-warm border-y border-silver/60 py-20">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 grid lg:grid-cols-2 gap-12 items-center">
          <motion.div {...reveal}>
            <span className="text-xs font-semibold uppercase tracking-[0.24em] text-maroon">Heritage Technique</span>
            <h2 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep">{t.sections.craftsmanship}</h2>
            <p className="mt-4 text-sm text-charcoal-soft leading-relaxed">
              Each curb link, helically braided rope strand, hand-chased kada cuff, and resonant ghungroo bell honors centuries of Indian silversmithing — paired with modern quality checks, precision weight transparency, and interactive 3D previews.
            </p>
            <ul className="mt-6 space-y-2.5 text-sm text-charcoal">
              {[
                'Precision net vs. gross weight recording per item',
                'Separate raw, WIP, finished, and damaged inventory buckets',
                'Protective finish and heirloom-grade box presentation',
              ].map((line) => (
                <li key={line} className="flex items-center gap-2.5">
                  <CheckCircle2 className="h-4 w-4 text-emerald-deep shrink-0" /> {line}
                </li>
              ))}
            </ul>
            <Link to="/dev/models" className="btn-emerald mt-8">Explore 3D Craft Showcase</Link>
          </motion.div>
          <div className="rounded-sm bg-emerald-hero p-8 text-ivory border border-gold/30 shadow-luxury">
            <div className="font-display text-3xl text-gold mb-2">Interactive Silver Atelier</div>
            <p className="text-sm text-silver/85 mb-6">
              Rotate and inspect all 7 procedural 3D silver models crafted directly in code — curb chain, rope chain, comfort-fit band, solitaire ring, double-chain payal, engraved kada, necklace, and pooja diya.
            </p>
            <div className="grid grid-cols-2 gap-3 text-xs">
              {['Curb Chain', 'Rope Chain', 'Solitaire Ring', 'Comfort Band', 'Ghungroo Payal', 'Engraved Kada', 'Teardrop Necklace', 'Pooja Diya'].map((m) => (
                <div key={m} className="rounded-sm border border-gold/25 bg-emerald-dark/60 px-3 py-2 text-ivory/90">{m}</div>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* 9. WHOLESALE CTA */}
      <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-20">
        <div className="rounded-sm bg-emerald-hero text-ivory p-8 sm:p-14 border border-gold/40 shadow-luxury grid lg:grid-cols-12 gap-8 items-center">
          <div className="lg:col-span-8">
            <span className="text-xs font-semibold uppercase tracking-[0.25em] text-gold">B2B Trade Program • All India</span>
            <h2 className="mt-3 font-display text-4xl sm:text-5xl font-semibold text-ivory leading-tight">
              {t.sections.wholesaleTitle}
            </h2>
            <p className="mt-4 text-sm sm:text-base text-silver/85 max-w-2xl">
              Apply with your GSTIN and business documents. Once approved by our team, unlock private wholesale making/wastage rates, tier discounts, MOQ ordering, and dedicated GST invoicing.
            </p>
          </div>
          <div className="lg:col-span-4 flex flex-col sm:flex-row lg:flex-col gap-3">
            <Link to="/wholesale" className="btn-gold w-full">Apply for Wholesale</Link>
            <Link to="/contact" className="btn-outline-ivory w-full">Speak With Trade Desk</Link>
          </div>
        </div>
      </section>

      {/* 10. REAL TESTIMONIALS — Strictly hidden if none exist in database! */}
      {testimonials.length > 0 && (
        <section className="bg-white border-y border-silver/60 py-20">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <h2 className="font-display text-4xl text-emerald-deep text-center mb-12">{t.sections.testimonials}</h2>
            <div className="grid md:grid-cols-3 gap-6">
              {testimonials.map((tm: { id: number; authorName: string; location?: string; quote: string; rating: number }) => (
                <div key={tm.id} className="card-luxury p-6">
                  <div className="flex gap-1 text-gold mb-3">
                    {Array.from({ length: tm.rating }).map((_, i) => <Star key={i} className="h-4 w-4 fill-gold" />)}
                  </div>
                  <p className="text-sm text-charcoal-soft italic leading-relaxed">“{tm.quote}”</p>
                  <div className="mt-4 text-xs font-semibold text-emerald-deep">{tm.authorName}{tm.location ? ` • ${tm.location}` : ''}</div>
                </div>
              ))}
            </div>
          </div>
        </section>
      )}

      {/* 11. SOCIAL ATELIER */}
      <section className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-16 text-center">
        <Instagram className="mx-auto h-6 w-6 text-emerald-deep mb-2" />
        <h2 className="font-display text-3xl text-emerald-deep">{t.sections.social}</h2>
        <p className="mt-2 text-sm text-charcoal-muted max-w-md mx-auto">
          Connect your verified Instagram and WhatsApp links in Admin Settings to display live atelier reels and festival launches.
        </p>
      </section>
    </div>
  );
}
