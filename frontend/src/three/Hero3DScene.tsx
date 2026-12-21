import { Component, Suspense, useEffect, useRef, useState, type ReactNode } from 'react';
import { Canvas, useFrame } from '@react-three/fiber';
import { ContactShadows, Environment, Float, Lightformer } from '@react-three/drei';
import * as THREE from 'three';
import { KadaModel, NecklaceModel, PayalModel, SolitaireRingModel } from './JewelleryModels';

function HeroCluster({ reducedMotion }: { reducedMotion: boolean }) {
  const groupRef = useRef<THREE.Group>(null);
  const pointerTarget = useRef({ x: 0, y: 0 });

  useEffect(() => {
    const onMove = (e: MouseEvent) => {
      pointerTarget.current.x = (e.clientX / window.innerWidth - 0.5) * 2;
      pointerTarget.current.y = (e.clientY / window.innerHeight - 0.5) * 2;
    };
    window.addEventListener('mousemove', onMove, { passive: true });
    return () => window.removeEventListener('mousemove', onMove);
  }, []);

  useFrame(({ clock }) => {
    if (!groupRef.current) return;
    if (reducedMotion) return;
    const scrollRatio = Math.min(1, window.scrollY / 650);
    const t = clock.getElapsedTime();
    const targetRotY = pointerTarget.current.x * 0.28 + Math.sin(t * 0.35) * 0.08 + scrollRatio * 0.45;
    const targetRotX = pointerTarget.current.y * 0.14 - scrollRatio * 0.22;
    groupRef.current.rotation.y = THREE.MathUtils.lerp(groupRef.current.rotation.y, targetRotY, 0.05);
    groupRef.current.rotation.x = THREE.MathUtils.lerp(groupRef.current.rotation.x, targetRotX, 0.05);
    groupRef.current.position.y = THREE.MathUtils.lerp(groupRef.current.position.y, -scrollRatio * 0.55, 0.05);
  });

  return (
    <group ref={groupRef} position={[0.45, 0.05, 0]}>
      {/* Centerpiece Necklace */}
      <Float speed={reducedMotion ? 0 : 1.2} rotationIntensity={reducedMotion ? 0 : 0.14} floatIntensity={reducedMotion ? 0 : 0.28}>
        <group position={[0.1, 0.32, 0.2]} rotation={[0.08, -0.25, 0]}>
          <NecklaceModel scale={1.15} />
        </group>
      </Float>

      {/* Solitaire Ring upper-left */}
      <Float speed={reducedMotion ? 0 : 1.7} rotationIntensity={reducedMotion ? 0 : 0.24} floatIntensity={reducedMotion ? 0 : 0.32}>
        <group position={[-1.45, 0.65, 0.4]} rotation={[0.35, 0.65, -0.2]}>
          <SolitaireRingModel scale={0.78} />
        </group>
      </Float>

      {/* Engraved Kada lower-right */}
      <Float speed={reducedMotion ? 0 : 1.35} rotationIntensity={reducedMotion ? 0 : 0.16} floatIntensity={reducedMotion ? 0 : 0.24}>
        <group position={[1.55, -0.45, -0.2]} rotation={[0.4, -0.65, 0.3]}>
          <KadaModel scale={0.82} />
        </group>
      </Float>

      {/* Payal with ghungroo bells lower-left */}
      <Float speed={reducedMotion ? 0 : 1.45} rotationIntensity={reducedMotion ? 0 : 0.12} floatIntensity={reducedMotion ? 0 : 0.2}>
        <group position={[-0.95, -0.95, 0.35]} rotation={[0.25, 0.22, -0.1]}>
          <PayalModel scale={0.72} reducedMotion={reducedMotion} />
        </group>
      </Float>
    </group>
  );
}

class HeroErrorBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() {
    if (this.state.failed) return null;
    return this.props.children;
  }
}

export function Hero3DScene() {
  const [ok, setOk] = useState(true);
  const [reducedMotion, setReducedMotion] = useState(false);

  useEffect(() => {
    try {
      const c = document.createElement('canvas');
      setOk(!!(window.WebGLRenderingContext && (c.getContext('webgl2') || c.getContext('webgl'))));
    } catch {
      setOk(false);
    }
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)');
    setReducedMotion(mq.matches);
  }, []);

  if (!ok) {
    return (
      <div className="pointer-events-none absolute inset-0 flex items-center justify-end pr-12 opacity-40">
        <div className="h-80 w-80 rounded-full border border-gold/50 bg-gradient-to-tr from-silver-muted/15 via-silver-bright/25 to-gold/20 blur-sm" />
      </div>
    );
  }

  return (
    <div className="absolute inset-0">
      <HeroErrorBoundary>
        <Canvas
          shadows
          dpr={[1, typeof window !== 'undefined' && window.innerWidth < 768 ? 1.35 : 2]}
          camera={{ position: [0, 0.2, 5.1], fov: 36 }}
          gl={{ antialias: true, alpha: true, powerPreference: 'high-performance' }}
        >
          <ambientLight intensity={0.42} color="#fff7ea" />
          <directionalLight position={[5, 6, 5]} intensity={2.4} castShadow color="#fff3dc" />
          <directionalLight position={[-5, 2.5, -3]} intensity={1.9} color="#C9A45C" />
          <pointLight position={[1.5, -1, 3]} intensity={1.1} color="#D9DCE1" />

          <Environment resolution={256} frames={1}>
            <Lightformer intensity={3.5} position={[0, 7, 3]} scale={[10, 4, 1]} color="#ffffff" />
            <Lightformer intensity={2.8} position={[-6, 3, 2]} rotation={[0, Math.PI / 2, 0]} scale={[7, 7, 1]} color="#f5dfae" />
            <Lightformer intensity={2.2} position={[6, 2, -2]} rotation={[0, -Math.PI / 2, 0]} scale={[7, 7, 1]} color="#d9e4ec" />
            <Lightformer intensity={1.4} position={[0, -5, 0]} rotation={[-Math.PI / 2, 0, 0]} scale={[14, 14, 1]} color="#0E3B34" />
          </Environment>

          <Suspense fallback={null}>
            <HeroCluster reducedMotion={reducedMotion} />
            <ContactShadows position={[0.4, -1.9, 0]} opacity={0.45} scale={9} blur={2.8} far={5} color="#041210" />
          </Suspense>
        </Canvas>
      </HeroErrorBoundary>
    </div>
  );
}
