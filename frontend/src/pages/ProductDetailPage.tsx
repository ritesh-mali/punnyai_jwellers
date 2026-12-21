import { lazy, Suspense, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Heart, ShieldCheck, ShoppingBag, Truck, Star, Info, ArrowLeft } from 'lucide-react';
import { api, apiErrorMessage, getGuestSessionToken } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';
import { formatINR, formatWeight } from '@/lib/format';
import { ProductCard, type ProductCardData } from '@/components/ProductCard';
import type { ModelType } from '@/three/JewelleryModels';

const JewelleryScene = lazy(() => import('@/three/JewelleryScene').then((m) => ({ default: m.JewelleryScene })));

export function ProductDetailPage() {
  const { slug } = useParams();
  const { user } = useAuthStore();
  const { toast, setCartOpen } = useUIStore();
  const qc = useQueryClient();

  const [selectedVariantId, setSelectedVariantId] = useState<number | null>(null);
  const [qty, setQty] = useState(1);
  const [viewMode, setViewMode] = useState<'3d' | 'photo'>('3d');
  const [pincode, setPincode] = useState('');
  const [serviceInfo, setServiceInfo] = useState<{ serviceable: boolean; couriers: { courierName: string; rate: number; estimatedDays: string; mode: string }[]; mode: string } | null>(null);
  const [reviewRating, setReviewRating] = useState(5);
  const [reviewTitle, setReviewTitle] = useState('');
  const [reviewComment, setReviewComment] = useState('');

  const { data: product, isLoading, error } = useQuery({
    queryKey: ['product', slug, user?.id],
    queryFn: () => api.get(`/products/${slug}`).then((r) => r.data),
    enabled: !!slug,
  });

  if (isLoading) {
    return (
      <div className="mx-auto max-w-7xl px-4 py-12 grid lg:grid-cols-2 gap-10">
        <div className="h-[460px] skeleton rounded-sm" />
        <div className="space-y-4">
          <div className="h-8 w-3/4 skeleton rounded-sm" />
          <div className="h-6 w-1/3 skeleton rounded-sm" />
          <div className="h-32 w-full skeleton rounded-sm" />
        </div>
      </div>
    );
  }

  if (error || !product) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-24 text-center">
        <h1 className="font-display text-4xl text-emerald-deep">Piece not found</h1>
        <Link to="/shop" className="btn-emerald mt-6">Back to Shop</Link>
      </div>
    );
  }

  const variants = product.variants ?? [];
  const activeVariant = variants.find((v: { id: number }) => v.id === selectedVariantId) || null;
  const price = activeVariant?.price ?? product.price;
  const stock = activeVariant ? activeVariant.availableStock : product.availableStock;
  const hasUploadedPhotos = product.images && product.images.length > 0;
  const isIllustrative3D = !product.glbUrl;

  const addToCart = async () => {
    try {
      const payload = { productId: product.id, variantId: activeVariant?.id ?? null, quantity: qty };
      if (user) {
        await api.post('/cart/items', payload);
      } else {
        await api.post(`/cart/guest/${getGuestSessionToken()}/items`, payload);
      }
      qc.invalidateQueries({ queryKey: ['cart'] });
      toast(`Added ${product.name} to your bag.`, 'success');
      setCartOpen(true);
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const checkPincode = async () => {
    try {
      const { data } = await api.get('/shipping/serviceability', { params: { pincode, weightKg: Math.max(0.25, Number(product.netWeightGrams) / 1000) } });
      setServiceInfo(data);
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  const submitReview = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const { data } = await api.post(`/products/${slug}/reviews`, { rating: reviewRating, title: reviewTitle, comment: reviewComment });
      toast(data.message, 'success');
      setReviewTitle(''); setReviewComment('');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  return (
    <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-10">
      <Link to="/shop" className="text-xs font-semibold uppercase tracking-wider text-maroon hover:underline inline-flex items-center gap-1 mb-6">
        <ArrowLeft className="h-3.5 w-3.5" /> Back to Collection
      </Link>

      <div className="grid lg:grid-cols-12 gap-10">
        {/* LEFT: 3D / GLB / Photo Viewer */}
        <div className="lg:col-span-6 space-y-3">
          <div className="card-luxury overflow-hidden relative">
            {product.isDemo && <span className="badge-demo absolute left-4 top-4 z-10">DEMO PRODUCT</span>}
            {viewMode === '3d' || !hasUploadedPhotos ? (
              <Suspense fallback={<div className="h-[460px] skeleton" />}>
                <JewelleryScene
                  modelType={(product.modelType || 'solitaire-ring') as ModelType}
                  glbUrl={product.glbUrl}
                  className="h-[400px] sm:h-[480px] w-full"
                />
              </Suspense>
            ) : (
              <img src={product.images[0].url} alt={product.name} className="h-[480px] w-full object-cover" />
            )}
          </div>

          {isIllustrative3D && (viewMode === '3d' || !hasUploadedPhotos) && (
            <div className="flex items-center gap-2 rounded-sm border border-amber-300 bg-amber-50 px-3.5 py-2 text-xs text-amber-950">
              <Info className="h-4 w-4 shrink-0" />
              <span><strong>Illustrative, not the actual product.</strong> Upload a verified GLB model or product photography in Admin to replace.</span>
            </div>
          )}

          {hasUploadedPhotos && (
            <div className="flex gap-2">
              <button onClick={() => setViewMode('3d')} className={`text-xs px-3 py-1.5 rounded-sm border ${viewMode === '3d' ? 'bg-emerald-deep text-ivory border-emerald-deep' : 'bg-white border-silver'}`}>3D Preview</button>
              <button onClick={() => setViewMode('photo')} className={`text-xs px-3 py-1.5 rounded-sm border ${viewMode === 'photo' ? 'bg-emerald-deep text-ivory border-emerald-deep' : 'bg-white border-silver'}`}>Photos ({product.images.length})</button>
            </div>
          )}

          {product.videoUrl && (
            <video src={product.videoUrl} controls className="w-full rounded-sm border border-silver" />
          )}
        </div>

        {/* RIGHT: Specifications, Live Price Breakdown, Actions */}
        <div className="lg:col-span-6 space-y-5">
          <div>
            <div className="flex items-center gap-2 text-xs uppercase tracking-[0.2em] text-maroon font-semibold">
              <span>{product.categoryName}</span>
              <span>•</span>
              <span>SKU: {activeVariant?.sku ?? product.sku}</span>
            </div>
            <h1 className="mt-2 font-display text-4xl sm:text-5xl font-semibold text-emerald-deep leading-tight">{product.name}</h1>
            <p className="mt-3 text-sm text-charcoal-soft leading-relaxed">{product.description || product.shortDescription}</p>
          </div>

          <div className="border-y border-silver py-4 flex flex-wrap items-baseline justify-between gap-4">
            {price?.rateAvailable ? (
              <div>
                <div className="text-3xl font-bold text-emerald-deep tabular-nums">{formatINR(price.finalPrice)}</div>
                <div className="text-xs text-charcoal-muted mt-0.5">
                  Inclusive of {price.taxPercent}% GST • Calculated live at 999 Silver {formatINR(price.ratePerGram999)}/g
                </div>
                {price.wholesale && (
                  <div className="mt-1 text-xs font-semibold text-maroon">
                    Approved Wholesale Pricing Active (Retail: {formatINR(price.retailFinalPrice)})
                  </div>
                )}
              </div>
            ) : (
              <div className="text-sm text-maroon font-semibold">Silver rate pending admin configuration</div>
            )}
            <span className={`text-xs font-bold uppercase px-2.5 py-1 rounded-sm ${stock > 0 ? 'bg-emerald-deep/10 text-emerald-deep' : 'bg-maroon/10 text-maroon'}`}>
              {stock > 0 ? `${stock} in stock` : 'Out of Stock'}
            </span>
          </div>

          {/* Variant selector */}
          {variants.length > 0 && (
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2">Select Size / Option</label>
              <div className="flex flex-wrap gap-2">
                {variants.map((v: { id: number; label: string; availableStock: number }) => (
                  <button
                    key={v.id}
                    onClick={() => setSelectedVariantId(v.id)}
                    className={`rounded-sm border px-3.5 py-2 text-xs font-medium transition ${
                      selectedVariantId === v.id
                        ? 'border-emerald-deep bg-emerald-deep text-ivory'
                        : 'border-silver bg-white text-charcoal hover:border-emerald-deep'
                    }`}
                  >
                    {v.label} ({v.availableStock})
                  </button>
                ))}
              </div>
            </div>
          )}

          {/* Add to cart row */}
          <div className="flex flex-wrap gap-3 pt-1">
            <div className="flex items-center border border-silver rounded-sm bg-white">
              <button onClick={() => setQty((q) => Math.max(1, q - 1))} className="px-3.5 py-3 text-sm hover:bg-ivory">−</button>
              <span className="px-4 text-sm font-semibold tabular-nums">{qty}</span>
              <button onClick={() => setQty((q) => Math.min(Math.max(1, stock), q + 1))} className="px-3.5 py-3 text-sm hover:bg-ivory">+</button>
            </div>
            <button onClick={addToCart} disabled={stock <= 0 || !price?.rateAvailable} className="btn-emerald flex-1 min-w-[180px]">
              <ShoppingBag className="h-4 w-4" /> Add to Bag
            </button>
            <button
              onClick={async () => {
                if (!user) return toast('Please sign in to save to wishlist.', 'info');
                const { data } = await api.post(`/account/wishlist/${product.id}`);
                toast(data.inWishlist ? 'Saved to wishlist.' : 'Removed from wishlist.', 'success');
              }}
              className="btn-outline-dark px-4"
              aria-label="Wishlist"
            >
              <Heart className="h-4 w-4" />
            </button>
          </div>

          {user?.role === 'WHOLESALE_CUSTOMER' && (
            <p className="text-xs text-maroon font-medium">Wholesale Minimum Order Quantity (MOQ): {product.wholesaleMoq} units</p>
          )}

          {/* Purity & Specs Table */}
          <div className="card-luxury p-5 space-y-2.5 text-sm">
            <div className="flex items-center gap-2 font-display text-xl font-semibold text-emerald-deep">
              <ShieldCheck className="h-5 w-5 text-emerald-deep" /> Metal Specifications
            </div>
            <div className="grid grid-cols-2 gap-y-2 text-xs pt-2 border-t border-silver/50">
              <span className="text-charcoal-muted">Purity</span><span className="font-semibold text-right">{product.purityLabel} ({product.fineness}/1000)</span>
              <span className="text-charcoal-muted">Hallmark Status</span><span className="font-semibold text-right">{product.hallmark}</span>
              <span className="text-charcoal-muted">Verified HUID</span><span className="font-semibold text-right">{product.huidVerified && product.huid ? product.huid : 'Not verified / not attached'}</span>
              <span className="text-charcoal-muted">Net Weight</span><span className="font-semibold text-right tabular-nums">{formatWeight(price.netWeightGrams)}</span>
              {product.grossWeightGrams && (<><span className="text-charcoal-muted">Gross Weight</span><span className="font-semibold text-right tabular-nums">{formatWeight(product.grossWeightGrams)}</span></>)}
              {product.dimensions && (<><span className="text-charcoal-muted">Dimensions</span><span className="font-semibold text-right">{product.dimensions}</span></>)}
            </div>
          </div>

          {/* Transparent Server Price Breakdown */}
          {price?.rateAvailable && (
            <div className="card-luxury p-5 space-y-2 text-xs">
              <h3 className="font-display text-xl font-semibold text-emerald-deep mb-2">Price Breakdown (Per Unit)</h3>
              <div className="flex justify-between"><span>Silver Metal Value ({formatWeight(price.netWeightGrams)} × {price.fineness}/1000 × {formatINR(price.ratePerGram999)})</span><span className="tabular-nums font-medium">{formatINR(price.metalCost)}</span></div>
              <div className="flex justify-between"><span>Making Charge</span><span className="tabular-nums">{formatINR(price.makingCharge)}</span></div>
              <div className="flex justify-between"><span>Wastage Charge</span><span className="tabular-nums">{formatINR(price.wastageCharge)}</span></div>
              <div className="flex justify-between"><span>Other Charges</span><span className="tabular-nums">{formatINR(price.otherCharges)}</span></div>
              <div className="flex justify-between"><span>Margin</span><span className="tabular-nums">{formatINR(price.marginAmount)}</span></div>
              {Number(price.saleDiscountAmount) > 0 && <div className="flex justify-between text-maroon"><span>Sale Discount</span><span className="tabular-nums">-{formatINR(price.saleDiscountAmount)}</span></div>}
              {Number(price.wholesaleTierDiscountAmount) > 0 && <div className="flex justify-between text-maroon"><span>Wholesale Tier Discount</span><span className="tabular-nums">-{formatINR(price.wholesaleTierDiscountAmount)}</span></div>}
              <div className="flex justify-between border-t border-silver/60 pt-2"><span>Taxable Value</span><span className="tabular-nums font-medium">{formatINR(price.taxableAmount)}</span></div>
              <div className="flex justify-between"><span>GST ({price.taxPercent}%)</span><span className="tabular-nums">{formatINR(price.taxAmount)}</span></div>
              <div className="flex justify-between border-t border-silver pt-2 text-sm font-bold text-emerald-deep"><span>Final Price</span><span className="tabular-nums">{formatINR(price.finalPrice)}</span></div>
            </div>
          )}

          {/* Pincode delivery estimate */}
          <div className="card-luxury p-5">
            <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-emerald-deep mb-2.5">
              <Truck className="h-4 w-4" /> Check Delivery Estimate
            </div>
            <div className="flex gap-2">
              <input value={pincode} onChange={(e) => setPincode(e.target.value)} maxLength={6} placeholder="Enter 6-digit pincode" className="input-luxury" />
              <button onClick={checkPincode} className="btn-outline-dark text-xs py-2 shrink-0">Check</button>
            </div>
            {serviceInfo && (
              <div className="mt-3 space-y-1.5 text-xs">
                {serviceInfo.mode === 'SIMULATED' && <span className="badge-simulated mb-1">SIMULATED ESTIMATES</span>}
                {serviceInfo.couriers.map((c) => (
                  <div key={c.courierName} className="flex justify-between text-charcoal-soft border-b border-silver/40 pb-1">
                    <span>{c.courierName} ({c.estimatedDays})</span>
                    <span className="font-semibold tabular-nums">{formatINR(c.rate)}</span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Reviews */}
      <section className="mt-16 pt-12 border-t border-silver">
        <h2 className="font-display text-3xl text-emerald-deep mb-6">Customer Reviews ({product.reviewCount ?? 0})</h2>
        <div className="grid lg:grid-cols-12 gap-8">
          <div className="lg:col-span-7 space-y-4">
            {(product.reviews ?? []).length === 0 ? (
              <p className="text-sm text-charcoal-muted">No verified reviews yet. We never display fabricated testimonials.</p>
            ) : (
              product.reviews.map((r: { id: number; authorName: string; rating: number; title: string; comment: string }) => (
                <div key={r.id} className="card-luxury p-5">
                  <div className="flex items-center gap-1 text-gold mb-1.5">
                    {Array.from({ length: r.rating }).map((_, i) => <Star key={i} className="h-3.5 w-3.5 fill-gold" />)}
                  </div>
                  <div className="font-semibold text-sm text-emerald-deep">{r.title || 'Verified Review'}</div>
                  <p className="text-sm text-charcoal-soft mt-1">{r.comment}</p>
                  <div className="text-xs text-charcoal-muted mt-2">— {r.authorName}</div>
                </div>
              ))
            )}
          </div>
          <form onSubmit={submitReview} className="lg:col-span-5 card-luxury p-5 space-y-3">
            <h3 className="font-display text-2xl text-emerald-deep">Write a Review</h3>
            <select value={reviewRating} onChange={(e) => setReviewRating(Number(e.target.value))} className="input-luxury">
              {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n} Stars</option>)}
            </select>
            <input value={reviewTitle} onChange={(e) => setReviewTitle(e.target.value)} placeholder="Title (optional)" className="input-luxury" />
            <textarea required rows={3} value={reviewComment} onChange={(e) => setReviewComment(e.target.value)} placeholder="Share your experience..." className="input-luxury" />
            <button type="submit" className="btn-emerald w-full text-xs">Submit for Moderation</button>
          </form>
        </div>
      </section>

      {/* Related items */}
      {product.related && product.related.length > 0 && (
        <section className="mt-16 pt-12 border-t border-silver">
          <h2 className="font-display text-3xl text-emerald-deep mb-6">Related Creations</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
            {product.related.map((r: ProductCardData) => <ProductCard key={r.id} product={r} />)}
          </div>
        </section>
      )}
    </div>
  );
}
