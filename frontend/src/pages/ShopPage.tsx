import { useState, useEffect } from 'react';
import { useParams, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { SlidersHorizontal, X } from 'lucide-react';
import { api } from '@/lib/api';
import { ProductCard, ProductCardSkeleton, type ProductCardData } from '@/components/ProductCard';
import { formatINR } from '@/lib/format';

export function ShopPage() {
  const { slug: routeCategory } = useParams();
  const [params, setParams] = useSearchParams();

  const [category, setCategory] = useState(routeCategory || params.get('category') || '');
  const [q, setQ] = useState(params.get('q') || '');
  const [purity, setPurity] = useState(params.get('purity') || '');
  const [hallmark, setHallmark] = useState('');
  const [minPrice, setMinPrice] = useState('');
  const [maxPrice, setMaxPrice] = useState('');
  const [minWeight, setMinWeight] = useState('');
  const [maxWeight, setMaxWeight] = useState('');
  const [inStock, setInStock] = useState(false);
  const [isNew, setIsNew] = useState(params.get('isNew') === 'true');
  const [bestseller, setBestseller] = useState(params.get('bestseller') === 'true');
  const [sort, setSort] = useState('');
  const [showMobileFilters, setShowMobileFilters] = useState(false);

  useEffect(() => {
    setCategory(routeCategory || params.get('category') || '');
    if (params.get('q') !== null) setQ(params.get('q') || '');
  }, [routeCategory, params]);

  const { data: categories = [] } = useQuery({
    queryKey: ['categories'],
    queryFn: () => api.get('/categories').then((r) => r.data),
  });
  const { data: purities = [] } = useQuery({
    queryKey: ['purities'],
    queryFn: () => api.get('/purities').then((r) => r.data),
  });

  const { data, isLoading } = useQuery({
    queryKey: ['products', { category, q, purity, hallmark, minPrice, maxPrice, minWeight, maxWeight, inStock, isNew, bestseller, sort }],
    queryFn: () => api.get('/products', {
      params: {
        category: category || undefined,
        q: q || undefined,
        purity: purity || undefined,
        hallmark: hallmark || undefined,
        minPrice: minPrice || undefined,
        maxPrice: maxPrice || undefined,
        minWeight: minWeight || undefined,
        maxWeight: maxWeight || undefined,
        inStock: inStock || undefined,
        isNew: isNew || undefined,
        bestseller: bestseller || undefined,
        sort: sort || undefined,
      },
    }).then((r) => r.data),
  });

  const items: ProductCardData[] = data?.items ?? [];

  const clearAll = () => {
    setCategory(''); setQ(''); setPurity(''); setHallmark('');
    setMinPrice(''); setMaxPrice(''); setMinWeight(''); setMaxWeight('');
    setInStock(false); setIsNew(false); setBestseller(false); setSort('');
    setParams({});
  };

  const FiltersBody = (
    <div className="space-y-5 text-sm">
      <div>
        <label className="block text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2">Search</label>
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Name or SKU..." className="input-luxury" />
      </div>
      <div>
        <label className="block text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2">Category</label>
        <select value={category} onChange={(e) => setCategory(e.target.value)} className="input-luxury">
          <option value="">All Categories</option>
          {categories.map((c: { id: number; name: string; slug: string }) => (
            <option key={c.id} value={c.slug}>{c.name}</option>
          ))}
        </select>
      </div>
      <div>
        <label className="block text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2">Purity</label>
        <select value={purity} onChange={(e) => setPurity(e.target.value)} className="input-luxury">
          <option value="">All Purities</option>
          {purities.map((p: { id: number; code: string; label: string }) => (
            <option key={p.id} value={p.code}>{p.label}</option>
          ))}
        </select>
      </div>
      <div>
        <label className="block text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2">Hallmark Filter</label>
        <input value={hallmark} onChange={(e) => setHallmark(e.target.value)} placeholder="e.g. BIS, Pending..." className="input-luxury" />
      </div>
      <div>
        <label className="block text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2">Price Range (₹)</label>
        <div className="grid grid-cols-2 gap-2">
          <input type="number" value={minPrice} onChange={(e) => setMinPrice(e.target.value)} placeholder="Min" className="input-luxury" />
          <input type="number" value={maxPrice} onChange={(e) => setMaxPrice(e.target.value)} placeholder="Max" className="input-luxury" />
        </div>
      </div>
      <div>
        <label className="block text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2">Weight Range (g)</label>
        <div className="grid grid-cols-2 gap-2">
          <input type="number" value={minWeight} onChange={(e) => setMinWeight(e.target.value)} placeholder="Min g" className="input-luxury" />
          <input type="number" value={maxWeight} onChange={(e) => setMaxWeight(e.target.value)} placeholder="Max g" className="input-luxury" />
        </div>
      </div>
      <div className="space-y-2 pt-1">
        <label className="flex items-center gap-2 cursor-pointer">
          <input type="checkbox" checked={inStock} onChange={(e) => setInStock(e.target.checked)} className="accent-emerald-deep" /> In Stock Only
        </label>
        <label className="flex items-center gap-2 cursor-pointer">
          <input type="checkbox" checked={isNew} onChange={(e) => setIsNew(e.target.checked)} className="accent-emerald-deep" /> New Arrivals
        </label>
        <label className="flex items-center gap-2 cursor-pointer">
          <input type="checkbox" checked={bestseller} onChange={(e) => setBestseller(e.target.checked)} className="accent-emerald-deep" /> Bestsellers
        </label>
      </div>
      <button onClick={clearAll} className="btn-outline-dark w-full text-xs py-2">Reset Filters</button>
    </div>
  );

  return (
    <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-12">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-8 border-b border-silver/70">
        <div>
          <span className="text-xs font-semibold uppercase tracking-[0.22em] text-maroon">
            {category ? 'Category' : 'Complete Catalog'}
          </span>
          <h1 className="mt-1 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep capitalize">
            {category ? category.replace('-', ' ') : 'Silver Jewellery Collection'}
          </h1>
          {data?.currentRate999 && (
            <p className="mt-2 text-xs text-charcoal-muted tabular-nums">
              Prices dynamically calculated using active 999 silver rate: <strong>{formatINR(data.currentRate999)}/g</strong>
            </p>
          )}
        </div>
        <div className="flex items-center gap-3">
          <button onClick={() => setShowMobileFilters(true)} className="lg:hidden btn-outline-dark text-xs py-2">
            <SlidersHorizontal className="h-3.5 w-3.5" /> Filters
          </button>
          <select value={sort} onChange={(e) => setSort(e.target.value)} className="input-luxury w-auto text-xs">
            <option value="">Sort: Featured</option>
            <option value="price_asc">Price: Low to High</option>
            <option value="price_desc">Price: High to Low</option>
            <option value="weight_desc">Weight: Heavy First</option>
          </select>
        </div>
      </div>

      <div className="mt-8 grid lg:grid-cols-12 gap-8">
        <aside className="hidden lg:block lg:col-span-3">
          <div className="card-luxury p-5 sticky top-28">{FiltersBody}</div>
        </aside>

        <div className="lg:col-span-9">
          <div className="mb-4 text-xs text-charcoal-muted">
            Showing <strong className="text-charcoal">{items.length}</strong> piece(s)
          </div>
          {isLoading ? (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
              {Array.from({ length: 6 }).map((_, i) => <ProductCardSkeleton key={i} />)}
            </div>
          ) : items.length === 0 ? (
            <div className="card-luxury p-14 text-center">
              <p className="font-display text-2xl text-emerald-deep">No pieces match these filters</p>
              <p className="text-sm text-charcoal-muted mt-1 mb-5">Try clearing a filter or searching by SKU or category.</p>
              <button onClick={clearAll} className="btn-emerald text-xs">Clear All Filters</button>
            </div>
          ) : (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
              {items.map((p) => <ProductCard key={p.id} product={p} />)}
            </div>
          )}
        </div>
      </div>

      {showMobileFilters && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-emerald-dark/60" onClick={() => setShowMobileFilters(false)} />
          <div className="relative z-10 w-80 max-w-full bg-ivory h-full p-6 overflow-y-auto shadow-2xl">
            <div className="flex items-center justify-between mb-6">
              <h3 className="font-display text-2xl text-emerald-deep">Filters</h3>
              <button onClick={() => setShowMobileFilters(false)}><X className="h-5 w-5" /></button>
            </div>
            {FiltersBody}
          </div>
        </div>
      )}
    </div>
  );
}
