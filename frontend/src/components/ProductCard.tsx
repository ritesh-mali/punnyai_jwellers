import { Link } from 'react-router-dom';
import { Heart, Sparkles } from 'lucide-react';
import { formatINR, formatWeight } from '@/lib/format';
import { api, apiErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/store/useAuthStore';
import { useUIStore } from '@/store/useUIStore';

export interface ProductCardData {
  id: number;
  sku: string;
  name: string;
  slug: string;
  categoryName: string;
  categorySlug: string;
  purityLabel: string;
  purityCode: string;
  fineness: number;
  hallmark: string;
  huid?: string | null;
  huidVerified?: boolean;
  netWeightGrams: number;
  modelType?: string;
  glbUrl?: string | null;
  featured?: boolean;
  bestseller?: boolean;
  isNewArrival?: boolean;
  onSale?: boolean;
  saleDiscountPercent?: number;
  isDemo?: boolean;
  inStock: boolean;
  lowStock?: boolean;
  availableStock: number;
  images?: { id: number; url: string; alt: string; primary: boolean }[];
  price: {
    rateAvailable: boolean;
    finalPrice: number;
    retailFinalPrice: number;
    wholesale: boolean;
    metalCost: number;
  };
}

/** Graceful SVG silhouette preview matching each silver jewellery category when no photo is uploaded yet */
function SilverPieceArt({ modelType, className = '' }: { modelType?: string; className?: string }) {
  return (
    <div className={`relative flex h-full w-full flex-col items-center justify-center bg-gradient-to-br from-[#F4EFE6] via-[#FAF7F2] to-[#E6E0D3] p-6 ${className}`}>
      <div className="relative flex h-36 w-36 items-center justify-center rounded-full border border-gold/30 bg-gradient-to-tr from-emerald-dark via-emerald-deep to-[#18544A] shadow-luxury">
        <svg viewBox="0 0 120 120" className="h-24 w-24 text-silver-bright drop-shadow-[0_4px_12px_rgba(255,255,255,0.28)]" fill="none" stroke="currentColor" strokeWidth="2.2">
          {(modelType === 'curb-chain' || modelType === 'rope-chain') && (
            <>
              <ellipse cx="38" cy="48" rx="14" ry="8" transform="rotate(-32 38 48)" />
              <ellipse cx="52" cy="60" rx="14" ry="8" transform="rotate(28 52 60)" />
              <ellipse cx="68" cy="62" rx="14" ry="8" transform="rotate(-24 68 62)" />
              <ellipse cx="83" cy="49" rx="14" ry="8" transform="rotate(34 83 49)" />
            </>
          )}
          {(modelType === 'solitaire-ring' || modelType === 'band-ring') && (
            <>
              <circle cx="60" cy="68" r="24" strokeWidth="6" />
              {modelType === 'solitaire-ring' && (
                <polygon points="60,24 72,38 60,46 48,38" fill="#F8FBFF" stroke="#C9A45C" strokeWidth="1.6" />
              )}
            </>
          )}
          {modelType === 'payal' && (
            <>
              <path d="M18 46 Q60 88 102 46" strokeWidth="2.5" />
              <path d="M22 55 Q60 95 98 55" strokeWidth="1.8" opacity="0.8" />
              {[36, 48, 60, 72, 84].map((x) => (
                <circle key={x} cx={x} cy={78 + (x === 60 ? 5 : 0)} r="3.6" fill="#E3E6EC" />
              ))}
            </>
          )}
          {modelType === 'kada' && (
            <>
              <path d="M32 76 A32 32 0 1 1 88 76" strokeWidth="8" strokeLinecap="round" />
              <circle cx="32" cy="76" r="5" fill="#C9A45C" stroke="none" />
              <circle cx="88" cy="76" r="5" fill="#C9A45C" stroke="none" />
            </>
          )}
          {modelType === 'necklace' && (
            <>
              <path d="M24 28 Q60 82 96 28" strokeWidth="2.4" />
              <path d="M60 56 C70 68 70 84 60 92 C50 84 50 68 60 56 Z" fill="#D9DCE1" stroke="#C9A45C" strokeWidth="1.6" />
              <circle cx="60" cy="75" r="4" fill="#6E1F35" stroke="none" />
            </>
          )}
          {modelType === 'pooja-diya' && (
            <>
              <path d="M24 66 Q60 94 96 66 L82 62 Q60 72 38 62 Z" fill="#D9DCE1" stroke="#E3E6EC" />
              <ellipse cx="60" cy="88" rx="18" ry="4" fill="#C9A45C" opacity="0.6" stroke="none" />
              <path d="M60 36 C68 48 66 58 60 60 C54 58 52 48 60 36 Z" fill="#FFD07A" stroke="none" />
            </>
          )}
          {!modelType && <circle cx="60" cy="60" r="24" strokeWidth="4" />}
        </svg>
      </div>
      <span className="mt-3 text-[10px] font-semibold uppercase tracking-[0.2em] text-charcoal-muted flex items-center gap-1">
        <Sparkles className="h-3 w-3 text-emerald-deep" /> Interactive 3D Ready
      </span>
    </div>
  );
}

export function ProductCard({ product }: { product: ProductCardData }) {
  const { user } = useAuthStore();
  const { toast } = useUIStore();
  const primaryImg = product.images?.find((i) => i.primary) || product.images?.[0];
  const hoverImg = product.images && product.images.length > 1 ? product.images[1] : null;

  const toggleWish = async (e: React.MouseEvent) => {
    e.preventDefault();
    if (!user) {
      toast('Please sign in to save items to your wishlist.', 'info');
      return;
    }
    try {
      const { data } = await api.post(`/account/wishlist/${product.id}`);
      toast(data.inWishlist ? 'Added to wishlist.' : 'Removed from wishlist.', 'success');
    } catch (err) {
      toast(apiErrorMessage(err), 'error');
    }
  };

  return (
    <Link
      to={`/product/${product.slug}`}
      className="group card-luxury flex flex-col overflow-hidden hover:-translate-y-1 hover:shadow-luxury hover:border-gold/50"
    >
      <div className="relative aspect-[4/4.2] overflow-hidden bg-[#F5EFE4]">
        {primaryImg ? (
          <>
            <img
              src={primaryImg.url}
              alt={primaryImg.alt}
              loading="lazy"
              className={`h-full w-full object-cover transition duration-700 ${hoverImg ? 'group-hover:opacity-0' : 'group-hover:scale-105'}`}
            />
            {hoverImg && (
              <img
                src={hoverImg.url}
                alt={hoverImg.alt}
                loading="lazy"
                className="absolute inset-0 h-full w-full object-cover opacity-0 transition duration-700 group-hover:opacity-100 group-hover:scale-105"
              />
            )}
          </>
        ) : (
          <SilverPieceArt modelType={product.modelType} className="transition duration-500 group-hover:scale-105" />
        )}

        {/* Badges */}
        <div className="absolute left-3 top-3 flex flex-col gap-1.5">
          {product.isDemo && <span className="badge-demo">DEMO</span>}
          {product.onSale && (
            <span className="rounded-sm bg-maroon px-2 py-0.5 text-[10px] font-bold uppercase tracking-widest text-ivory">
              -{product.saleDiscountPercent}% Off
            </span>
          )}
          {product.isNewArrival && (
            <span className="rounded-sm bg-emerald-deep px-2 py-0.5 text-[10px] font-semibold uppercase tracking-widest text-gold">
              New
            </span>
          )}
        </div>

        <button
          onClick={toggleWish}
          aria-label="Toggle wishlist"
          className="absolute right-3 top-3 flex h-8 w-8 items-center justify-center rounded-full bg-white/90 text-emerald-deep shadow-sm transition hover:bg-emerald-deep hover:text-gold"
        >
          <Heart className="h-4 w-4" />
        </button>

        {!product.inStock && (
          <div className="absolute inset-x-0 bottom-0 bg-emerald-dark/80 py-1.5 text-center text-[11px] font-semibold uppercase tracking-widest text-ivory">
            Out of Stock
          </div>
        )}
      </div>

      <div className="flex flex-1 flex-col p-4">
        <div className="flex items-center justify-between text-[11px] uppercase tracking-wider text-charcoal-muted">
          <span>{product.categoryName}</span>
          <span className="font-semibold text-emerald-deep">{product.purityCode}</span>
        </div>
        <h3 className="mt-1 font-display text-xl font-semibold text-emerald-deep leading-snug group-hover:text-maroon transition">
          {product.name}
        </h3>
        <div className="mt-1.5 text-xs text-charcoal-muted">
          Net Wt: <span className="tabular-nums font-medium text-charcoal">{formatWeight(product.netWeightGrams)}</span>
          {product.huidVerified && product.huid && <span> • HUID: {product.huid}</span>}
        </div>
        <div className="mt-auto pt-3 flex items-baseline justify-between border-t border-silver/50">
          {product.price?.rateAvailable ? (
            <div>
              <div className="text-base font-bold text-emerald-deep tabular-nums">
                {formatINR(product.price.finalPrice)}
              </div>
              {product.price.wholesale && (
                <div className="text-[11px] text-maroon font-medium">
                  Wholesale (Retail {formatINR(product.price.retailFinalPrice)})
                </div>
              )}
            </div>
          ) : (
            <span className="text-xs text-charcoal-muted">Rate pending</span>
          )}
          <span className="text-xs font-semibold uppercase tracking-wider text-maroon group-hover:underline">
            View →
          </span>
        </div>
      </div>
    </Link>
  );
}

export function ProductCardSkeleton() {
  return (
    <div className="card-luxury overflow-hidden">
      <div className="aspect-[4/4.2] skeleton" />
      <div className="p-4 space-y-2.5">
        <div className="h-3 w-1/2 skeleton rounded-sm" />
        <div className="h-5 w-4/5 skeleton rounded-sm" />
        <div className="h-3 w-1/3 skeleton rounded-sm" />
        <div className="h-6 w-1/2 skeleton rounded-sm mt-3" />
      </div>
    </div>
  );
}
