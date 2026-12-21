import { lazy, Suspense, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, RotateCw } from 'lucide-react';
import type { ModelType } from '@/three/JewelleryModels';

const JewelleryScene = lazy(() => import('@/three/JewelleryScene').then((m) => ({ default: m.JewelleryScene })));

const MODELS: { type: ModelType; name: string; spec: string }[] = [
  { type: 'curb-chain', name: 'Curb Chain', spec: 'Instanced interlocking twisted oval links along a Catmull-Rom curve with clasp.' },
  { type: 'rope-chain', name: 'Rope Chain', spec: 'Three helically braided strands wrapped around a curved Frenet spine.' },
  { type: 'band-ring', name: 'Comfort-Fit Band Ring', spec: 'Lathed domed exterior with comfort-curved interior and satin bevel grooves.' },
  { type: 'solitaire-ring', name: 'Prong-Set Solitaire Ring', spec: 'Cathedral shank, 6-prong sculpted basket, and refractive faceted gemstone.' },
  { type: 'payal', name: 'Ghungroo Double-Chain Payal', spec: 'Fine double draped chains with slit lathed ghungroo bells and gentle sway.' },
  { type: 'kada', name: 'Engraved Heritage Kada', spec: 'Open cuff with rounded capsule terminals and procedural Indian bump engraving.' },
  { type: 'necklace', name: 'Teardrop Pendant Necklace', spec: 'Draped chain, ornate teardrop pendant, bezel-set maroon stone, and silver drops.' },
  { type: 'pooja-diya', name: 'Sacred Pooja Diya', spec: 'Lathed Indian oil lamp profile with sculpted spout beak and warm wick glow.' },
];

export function DevModelsPage() {
  const [selected, setSelected] = useState<ModelType>('necklace');
  const [dark, setDark] = useState(true);
  const active = MODELS.find((m) => m.type === selected) || MODELS[0];

  return (
    <div className="min-h-screen bg-ivory py-12">
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-8">
          <div>
            <Link to="/" className="text-xs font-semibold uppercase tracking-wider text-maroon hover:underline inline-flex items-center gap-1 mb-2">
              <ArrowLeft className="h-3.5 w-3.5" /> Back to Store
            </Link>
            <h1 className="font-display text-4xl sm:text-5xl font-semibold text-emerald-deep">3D Jewellery Review Lab</h1>
            <p className="text-sm text-charcoal-soft mt-1">
              Procedural React Three Fiber models • Silver PBR (metalness 1.0, roughness 0.12–0.24) • Warm antique gold rim light
            </p>
          </div>
          <button onClick={() => setDark((d) => !d)} className="btn-outline-dark text-xs self-start">
            Backdrop: {dark ? 'Emerald Studio' : 'Warm Ivory'}
          </button>
        </div>

        <div className="grid lg:grid-cols-12 gap-8">
          <div className="lg:col-span-8 card-luxury overflow-hidden">
            <Suspense fallback={<div className="h-[480px] skeleton" />}>
              <JewelleryScene modelType={selected} darkBackdrop={dark} className="h-[460px] sm:h-[520px] w-full" />
            </Suspense>
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 bg-white px-6 py-4 border-t border-silver/60">
              <div>
                <h2 className="font-display text-2xl font-semibold text-emerald-deep">{active.name}</h2>
                <p className="text-xs text-charcoal-muted">{active.spec}</p>
              </div>
              <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wider text-emerald-deep shrink-0">
                <RotateCw className="h-3.5 w-3.5" /> Drag to rotate • Scroll to zoom
              </span>
            </div>
          </div>

          <div className="lg:col-span-4 space-y-2.5">
            {MODELS.map((m) => (
              <button
                key={m.type}
                onClick={() => setSelected(m.type)}
                className={`w-full text-left rounded-sm border p-4 transition ${
                  selected === m.type
                    ? 'border-gold bg-emerald-deep text-ivory shadow-card'
                    : 'border-silver bg-white text-charcoal hover:border-emerald-deep'
                }`}
              >
                <div className="font-display text-xl font-semibold">{m.name}</div>
                <div className={`text-xs mt-1 ${selected === m.type ? 'text-silver/85' : 'text-charcoal-muted'}`}>{m.spec}</div>
              </button>
            ))}
            <div className="rounded-sm border border-amber-300 bg-amber-50 p-3.5 text-xs text-amber-950">
              <strong>Transparency Rule:</strong> Generic procedural models shown on product pages without an uploaded product GLB are always labeled <em>“Illustrative, not the actual product”</em>.
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
