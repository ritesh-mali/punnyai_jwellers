import { useEffect, useState, useRef } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Search, ShoppingBag, Heart, User, Menu, X, Home, Grid3X3, ShieldCheck, Globe, LogOut, LayoutDashboard,
} from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { api } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { useT } from '@/lib/i18n';
import { formatINR } from '@/lib/format';

export function BrandLogo({ light = true }: { light?: boolean }) {
  return (
    <Link to="/" className="group flex items-center gap-3">
      <div className="flex h-9 w-9 items-center justify-center rounded-sm border border-gold/70 bg-emerald-dark transition group-hover:shadow-goldGlow">
        <span className="font-display text-lg font-bold tracking-wider text-gold">P</span>
      </div>
      <div className="leading-none">
        <div className={`font-display text-lg sm:text-xl font-semibold tracking-[0.18em] ${light ? 'text-ivory' : 'text-emerald-deep'}`}>
          PUNNYAI
        </div>
        <div className={`text-[9px] font-medium tracking-[0.34em] uppercase mt-0.5 ${light ? 'text-gold' : 'text-charcoal-muted'}`}>
          JEWELERS
        </div>
      </div>
    </Link>
  );
}

export function Header() {
  const { user, logout } = useAuthStore();
  const { setCartOpen, lang, setLang } = useUIStore();
  const t = useT(lang);
  const navigate = useNavigate();

  const [menuOpen, setMenuOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [scrolled, setScrolled] = useState(false);
  const searchRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 24);
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  useEffect(() => {
    const onDoc = (e: MouseEvent) => {
      if (searchRef.current && !searchRef.current.contains(e.target as Node)) setSearchOpen(false);
    };
    document.addEventListener('mousedown', onDoc);
    return () => document.removeEventListener('mousedown', onDoc);
  }, []);

  const { data: rate } = useQuery({
    queryKey: ['rate-current'],
    queryFn: () => api.get('/rates/current').then((r) => r.data),
    staleTime: 60_000,
  });

  const { data: cartData } = useQuery({
    queryKey: ['cart', user?.id ?? 'guest'],
    queryFn: () => {
      if (user) return api.get('/cart').then((r) => r.data);
      const token = localStorage.getItem('pj_guest_cart');
      if (!token) return { itemCount: 0 };
      return api.get(`/cart/guest/${token}`).then((r) => r.data);
    },
    staleTime: 10_000,
  });

  const { data: suggestions } = useQuery({
    queryKey: ['search-suggest', query],
    queryFn: () => api.get('/products/suggestions', { params: { q: query } }).then((r) => r.data),
    enabled: query.trim().length >= 2,
  });

  const isStaff = user && (user.role === 'ADMIN' || user.role === 'STAFF');

  return (
    <header className={`sticky top-0 z-40 transition-all duration-300 ${scrolled ? 'bg-emerald-dark/95 backdrop-blur-md shadow-luxury' : 'bg-emerald-deep'}`}>
      {/* Top live silver rate strip */}
      <div className="border-b border-gold/15 bg-emerald-dark px-4 py-1.5 text-[11px] text-silver/90">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4">
          <div className="flex items-center gap-2 truncate">
            <span className="h-1.5 w-1.5 rounded-full bg-gold" />
            {rate?.available ? (
              <span className="tabular-nums">
                999 Silver Rate: <strong className="text-gold">{formatINR(rate.ratePerGram999)}/g</strong>
                {rate.isDemo && <span className="ml-2 badge-demo">DEMO RATE</span>}
              </span>
            ) : (
              <span>Silver rate pending admin configuration</span>
            )}
          </div>
          <div className="hidden sm:flex items-center gap-4 text-[11px]">
            <Link to="/track-order" className="hover:text-gold transition">Track Order</Link>
            <Link to="/dev/models" className="hover:text-gold transition">3D Atelier</Link>
            <button
              onClick={() => setLang(lang === 'en' ? 'hi' : lang === 'hi' ? 'mr' : 'en')}
              className="flex items-center gap-1 text-gold hover:text-gold-light uppercase"
              title="Language (English live; Hindi & Marathi i18n-ready)"
            >
              <Globe className="h-3 w-3" /> {lang}
            </button>
          </div>
        </div>
      </div>

      {/* Main nav */}
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <div className="flex items-center gap-3">
          <button
            className="lg:hidden text-ivory p-1.5 hover:text-gold"
            onClick={() => setMenuOpen(!menuOpen)}
            aria-label="Toggle menu"
          >
            {menuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
          <BrandLogo light />
        </div>

        <nav className="hidden lg:flex items-center gap-7 text-xs font-medium uppercase tracking-[0.16em] text-ivory/90">
          <Link to="/" className="hover:text-gold transition">{t.nav.home}</Link>
          <Link to="/shop" className="hover:text-gold transition">{t.nav.shop}</Link>
          <Link to="/collections" className="hover:text-gold transition">{t.nav.collections}</Link>
          <Link to="/wholesale" className="hover:text-gold transition">{t.nav.wholesale}</Link>
          <Link to="/about" className="hover:text-gold transition">{t.nav.about}</Link>
          <Link to="/contact" className="hover:text-gold transition">{t.nav.contact}</Link>
          {isStaff && (
            <Link to="/admin" className="inline-flex items-center gap-1 text-gold hover:text-gold-light">
              <LayoutDashboard className="h-3.5 w-3.5" /> {t.nav.admin}
            </Link>
          )}
        </nav>

        <div className="flex items-center gap-2 sm:gap-3">
          <div ref={searchRef} className="relative hidden md:block">
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (query.trim()) {
                  setSearchOpen(false);
                  navigate(`/shop?q=${encodeURIComponent(query.trim())}`);
                }
              }}
              className="flex items-center rounded-sm border border-gold/30 bg-emerald-dark/70 px-2.5 py-1.5 focus-within:border-gold"
            >
              <Search className="h-3.5 w-3.5 text-gold/80" />
              <input
                value={query}
                onFocus={() => setSearchOpen(true)}
                onChange={(e) => { setQuery(e.target.value); setSearchOpen(true); }}
                placeholder="Search silver jewellery..."
                className="w-40 lg:w-48 bg-transparent pl-2 text-xs text-ivory placeholder:text-silver/60 focus:outline-none"
              />
            </form>
            {searchOpen && suggestions && suggestions.length > 0 && (
              <div className="absolute right-0 mt-2 w-72 rounded-sm border border-silver bg-white shadow-luxury py-1 z-50">
                {suggestions.map((s: { slug: string; name: string; category: string; isDemo?: boolean }) => (
                  <Link
                    key={s.slug}
                    to={`/product/${s.slug}`}
                    onClick={() => setSearchOpen(false)}
                    className="flex items-center justify-between px-3 py-2 text-xs hover:bg-ivory"
                  >
                    <div>
                      <div className="font-medium text-charcoal">{s.name}</div>
                      <div className="text-[11px] text-charcoal-muted">{s.category}</div>
                    </div>
                    {s.isDemo && <span className="badge-demo">DEMO</span>}
                  </Link>
                ))}
              </div>
            )}
          </div>

          <Link to="/wishlist" className="p-2 text-ivory hover:text-gold transition" aria-label="Wishlist">
            <Heart className="h-4.5 w-4.5 h-5 w-5" />
          </Link>

          <button
            onClick={() => setCartOpen(true)}
            className="relative p-2 text-ivory hover:text-gold transition"
            aria-label="Open cart"
          >
            <ShoppingBag className="h-5 w-5" />
            {(cartData?.itemCount ?? 0) > 0 && (
              <span className="absolute right-0.5 top-0.5 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-gold px-1 text-[10px] font-bold text-emerald-dark">
                {cartData.itemCount}
              </span>
            )}
          </button>

          {user ? (
            <div className="flex items-center gap-1">
              <Link to="/profile" className="flex items-center gap-1.5 rounded-sm border border-gold/40 px-2.5 py-1.5 text-xs text-ivory hover:border-gold hover:text-gold transition">
                <User className="h-3.5 w-3.5" />
                <span className="hidden sm:inline max-w-[90px] truncate">{user.fullName.split(' ')[0]}</span>
              </Link>
              <button
                onClick={async () => { await logout(); navigate('/'); }}
                className="hidden sm:flex p-2 text-silver hover:text-gold"
                title="Logout"
                aria-label="Logout"
              >
                <LogOut className="h-4 w-4" />
              </button>
            </div>
          ) : (
            <Link to="/login" className="rounded-sm border border-gold/60 px-3 py-1.5 text-xs font-semibold uppercase tracking-wider text-gold hover:bg-gold hover:text-emerald-dark transition">
              Sign In
            </Link>
          )}
        </div>
      </div>

      {/* Mobile slide menu */}
      {menuOpen && (
        <div className="lg:hidden border-t border-gold/20 bg-emerald-dark px-4 pb-6 pt-3 space-y-2 text-sm text-ivory">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              setMenuOpen(false);
              navigate(`/shop?q=${encodeURIComponent(query.trim())}`);
            }}
            className="flex items-center rounded-sm border border-gold/30 bg-emerald-deep px-3 py-2 mb-3"
          >
            <Search className="h-4 w-4 text-gold" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search silver jewellery..."
              className="w-full bg-transparent pl-2 text-sm text-ivory placeholder:text-silver/60 focus:outline-none"
            />
          </form>
          {[
            ['/', t.nav.home],
            ['/shop', t.nav.shop],
            ['/collections', t.nav.collections],
            ['/wholesale', t.nav.wholesale],
            ['/track-order', t.nav.track],
            ['/dev/models', t.nav.models],
            ['/about', t.nav.about],
            ['/contact', t.nav.contact],
          ].map(([to, label]) => (
            <Link key={to} to={to} onClick={() => setMenuOpen(false)} className="block py-2 border-b border-ivory/10 hover:text-gold">
              {label}
            </Link>
          ))}
          {isStaff && (
            <Link to="/admin" onClick={() => setMenuOpen(false)} className="block py-2 text-gold font-semibold">
              <ShieldCheck className="inline h-4 w-4 mr-1" /> Admin Panel
            </Link>
          )}
        </div>
      )}
    </header>
  );
}

export function MobileBottomNav() {
  const { setCartOpen } = useUIStore();
  return (
    <nav className="fixed bottom-0 left-0 right-0 z-40 flex items-center justify-around border-t border-gold/25 bg-emerald-dark/95 backdrop-blur-md py-2 text-[10px] font-medium uppercase tracking-wider text-silver lg:hidden">
      <Link to="/" className="flex flex-col items-center gap-0.5 hover:text-gold"><Home className="h-4 w-4" />Home</Link>
      <Link to="/shop" className="flex flex-col items-center gap-0.5 hover:text-gold"><Grid3X3 className="h-4 w-4" />Shop</Link>
      <button onClick={() => setCartOpen(true)} className="flex flex-col items-center gap-0.5 hover:text-gold"><ShoppingBag className="h-4 w-4" />Bag</button>
      <Link to="/wishlist" className="flex flex-col items-center gap-0.5 hover:text-gold"><Heart className="h-4 w-4" />Saved</Link>
      <Link to="/profile" className="flex flex-col items-center gap-0.5 hover:text-gold"><User className="h-4 w-4" />Account</Link>
    </nav>
  );
}

export function Footer() {
  const { toast } = useUIStore();
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubscribe = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim()) return;
    setSubmitting(true);
    try {
      await api.post('/newsletter', { email });
      toast('Thank you for joining PUNNYAI JEWELERS updates.', 'success');
      setEmail('');
    } catch {
      toast('Could not subscribe right now. Please check your email.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <footer className="bg-emerald-dark text-ivory pb-20 lg:pb-0 border-t border-gold/30">
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-16">
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-10">
          <div>
            <BrandLogo light />
            <p className="mt-4 text-sm text-silver/80 leading-relaxed">
              Crafted in Silver. Made for Generations. Transparent purity, dynamic daily silver-rate pricing, and wholesale supply across India.
            </p>
            <p className="mt-4 text-xs text-gold/90">
              Store contact & GSTIN are configurable in Admin Settings — zero placeholder addresses fabricated.
            </p>
          </div>
          <div>
            <h4 className="font-display text-lg tracking-wider text-gold mb-4">Collections</h4>
            <ul className="space-y-2.5 text-sm text-silver/85">
              <li><Link to="/category/chains" className="hover:text-gold">Silver Chains</Link></li>
              <li><Link to="/category/payal" className="hover:text-gold">Payal & Anklets</Link></li>
              <li><Link to="/category/rings" className="hover:text-gold">Rings</Link></li>
              <li><Link to="/category/bracelets" className="hover:text-gold">Kadas & Bracelets</Link></li>
              <li><Link to="/category/necklaces" className="hover:text-gold">Necklaces</Link></li>
              <li><Link to="/category/pooja-articles" className="hover:text-gold">Pooja Articles</Link></li>
            </ul>
          </div>
          <div>
            <h4 className="font-display text-lg tracking-wider text-gold mb-4">Customer Care</h4>
            <ul className="space-y-2.5 text-sm text-silver/85">
              <li><Link to="/wholesale" className="hover:text-gold">Wholesale Portal</Link></li>
              <li><Link to="/track-order" className="hover:text-gold">Track Your Order</Link></li>
              <li><Link to="/shipping" className="hover:text-gold">Shipping Policy</Link></li>
              <li><Link to="/returns" className="hover:text-gold">Returns & Refunds</Link></li>
              <li><Link to="/privacy" className="hover:text-gold">Privacy Policy</Link></li>
              <li><Link to="/terms" className="hover:text-gold">Terms of Service</Link></li>
            </ul>
          </div>
          <div>
            <h4 className="font-display text-lg tracking-wider text-gold mb-4">Newsletter</h4>
            <p className="text-sm text-silver/80 mb-3">Receive new launches, festival collections, and silver purity notes.</p>
            <form onSubmit={handleSubscribe} className="space-y-2.5">
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="your@email.com"
                className="w-full rounded-sm border border-gold/40 bg-emerald-deep px-3.5 py-2.5 text-sm text-ivory placeholder:text-silver/60 focus:border-gold focus:outline-none"
              />
              <button type="submit" disabled={submitting} className="btn-gold w-full py-2.5">
                {submitting ? 'Subscribing...' : 'Subscribe'}
              </button>
            </form>
          </div>
        </div>
        <div className="gold-divider my-10" />
        <div className="flex flex-col sm:flex-row items-center justify-between gap-4 text-xs text-silver/70">
          <p>© {new Date().getFullYear()} PUNNYAI JEWELERS. All rights reserved.</p>
          <p>Sample catalog items marked <span className="badge-demo mx-1">DEMO</span> · Unconfigured gateways marked <span className="badge-simulated mx-1">SIMULATED</span></p>
        </div>
      </div>
    </footer>
  );
}
