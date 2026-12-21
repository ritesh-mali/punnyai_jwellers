import { Component, Suspense, useEffect, useState, type ReactNode } from 'react';
import { Canvas } from '@react-three/fiber';
import { ContactShadows, Environment, Float, Lightformer, OrbitControls, useGLTF } from '@react-three/drei';
import { JewelleryModel, type ModelType } from './JewelleryModels';

function checkWebGLSupport(): boolean {
  try {
    const canvas = document.createElement('canvas');
    return !!(window.WebGLRenderingContext && (canvas.getContext('webgl2') || canvas.getContext('webgl')));
  } catch {
    return false;
  }
}

class SceneErrorBoundary extends Component<{ fallback: ReactNode; children: ReactNode }, { hasError: boolean }> {
  state = { hasError: false };
  static getDerivedStateFromError() { return { hasError: true }; }
  render() { return this.state.hasError ? this.props.fallback : this.props.children; }
}

function GlbLoader({ url }: { url: string }) {
  const { scene } = useGLTF(url);
  return <primitive object={scene} />;
}

export function SilverStudioFallback({ label }: { label: string }) {
  return (
    <div className="flex h-full w-full flex-col items-center justify-center bg-gradient-to-br from-emerald-dark via-emerald-deep to-emerald-dark text-ivory p-6 text-center">
      <div className="h-24 w-24 rounded-full border border-gold/50 bg-gradient-to-tr from-silver-muted/20 via-silver-bright/30 to-gold/20 shadow-goldGlow mb-4" />
      <p className="font-display text-xl tracking-wide">{label}</p>
      <p className="text-xs text-silver/80 mt-1">Interactive 3D preview unavailable on this device</p>
    </div>
  );
}

export function JewelleryScene({
  modelType = 'solitaire-ring',
  glbUrl,
  interactive = true,
  className = 'h-[360px] w-full',
  darkBackdrop = true,
  autoRotate = true,
}: {
  modelType?: ModelType;
  glbUrl?: string | null;
  interactive?: boolean;
  className?: string;
  darkBackdrop?: boolean;
  autoRotate?: boolean;
}) {
  const [webglOk, setWebglOk] = useState(true);
  const [reducedMotion, setReducedMotion] = useState(false);

  useEffect(() => {
    setWebglOk(checkWebGLSupport());
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)');
    setReducedMotion(mq.matches);
    const listener = (e: MediaQueryListEvent) => setReducedMotion(e.matches);
    mq.addEventListener('change', listener);
    return () => mq.removeEventListener('change', listener);
  }, []);

  if (!webglOk) {
    return (
      <div className={className}>
        <SilverStudioFallback label={modelType.replace('-', ' ').toUpperCase()} />
      </div>
    );
  }

  return (
    <div className={`relative overflow-hidden ${darkBackdrop ? 'bg-emerald-hero' : 'bg-[#F5EFE4]'} ${className}`}>
      <SceneErrorBoundary fallback={<SilverStudioFallback label={modelType.replace('-', ' ').toUpperCase()} />}>
        <Canvas
          shadows
          dpr={[1, typeof window !== 'undefined' && window.innerWidth < 768 ? 1.5 : 2]}
          camera={{ position: [0, 0.35, 3.6], fov: 36 }}
          gl={{ antialias: true, alpha: true, powerPreference: 'high-performance' }}
        >
          <ambientLight intensity={0.45} color="#fff7ea" />
          <directionalLight position={[4, 6, 5]} intensity={2.2} castShadow color="#fff3e0" shadow-mapSize={[1024, 1024]} />
          {/* Warm antique gold rim light */}
          <directionalLight position={[-4.5, 2.5, -3.5]} intensity={1.65} color="#C9A45C" />
          <pointLight position={[0, -2, 3]} intensity={0.9} color="#D9DCE1" />

          <Environment resolution={256} frames={1}>
            <Lightformer intensity={3.2} position={[0, 6, 3]} scale={[8, 4, 1]} color="#ffffff" />
            <Lightformer intensity={2.4} position={[-6, 2, 2]} rotation={[0, Math.PI / 2, 0]} scale={[6, 6, 1]} color="#f6e6c2" />
            <Lightformer intensity={2.0} position={[6, 2, -2]} rotation={[0, -Math.PI / 2, 0]} scale={[6, 6, 1]} color="#e2e8f0" />
            <Lightformer intensity={1.2} position={[0, -4, 0]} rotation={[-Math.PI / 2, 0, 0]} scale={[12, 12, 1]} color="#0E3B34" />
          </Environment>

          <Suspense fallback={null}>
            <Float
              speed={reducedMotion ? 0 : 1.4}
              rotationIntensity={reducedMotion ? 0 : 0.18}
              floatIntensity={reducedMotion ? 0 : 0.28}
            >
              {glbUrl ? <GlbLoader url={glbUrl} /> : <JewelleryModel type={modelType} scale={1.08} reducedMotion={reducedMotion} />}
            </Float>
            <ContactShadows
              position={[0, -1.25, 0]}
              opacity={darkBackdrop ? 0.55 : 0.28}
              scale={5.5}
              blur={2.4}
              far={4}
              color="#081F1C"
            />
          </Suspense>

          {interactive && (
            <OrbitControls
              enablePan={false}
              enableZoom
              minDistance={2.1}
              maxDistance={6.2}
              autoRotate={autoRotate && !reducedMotion}
              autoRotateSpeed={1.2}
            />
          )}
        </Canvas>
      </SceneErrorBoundary>
    </div>
  );
}
