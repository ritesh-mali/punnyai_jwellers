import { useMemo, useRef, useEffect } from 'react';
import { useFrame } from '@react-three/fiber';
import * as THREE from 'three';
import {
  createAntiqueSilverMaterial,
  createEngravingBumpTexture,
  createFineSilverMaterial,
} from './proceduralTextures';

export type ModelType =
  | 'curb-chain'
  | 'rope-chain'
  | 'band-ring'
  | 'solitaire-ring'
  | 'payal'
  | 'kada'
  | 'necklace'
  | 'pooja-diya';

/** Helper: Creates an oval, slightly flattened twisted curb link geometry */
function buildCurbLinkGeometry(): THREE.BufferGeometry {
  const geom = new THREE.TorusGeometry(0.11, 0.032, 16, 36);
  const pos = geom.attributes.position;
  for (let i = 0; i < pos.count; i++) {
    let x = pos.getX(i) * 1.42;
    let y = pos.getY(i) * 0.86;
    let z = pos.getZ(i) * 0.72;
    // Slight classic curb diamond-cut twist along X
    const angle = x * 2.1;
    const ny = y * Math.cos(angle) - z * Math.sin(angle);
    const nz = y * Math.sin(angle) + z * Math.cos(angle);
    pos.setXYZ(i, x, ny, nz);
  }
  geom.computeVertexNormals();
  return geom;
}

/** 1. CURB CHAIN — interlocking twisted oval links instanced along a curve */
export function CurbChainModel({ scale = 1 }: { scale?: number }) {
  const meshRef = useRef<THREE.InstancedMesh>(null);
  const mat = useMemo(() => createFineSilverMaterial(0.14), []);
  const geom = useMemo(() => buildCurbLinkGeometry(), []);
  const linkCount = 46;

  useEffect(() => {
    const mesh = meshRef.current;
    if (!mesh) return;
    const pts: THREE.Vector3[] = [];
    for (let i = 0; i <= 24; i++) {
      const t = i / 24;
      const a = Math.PI * 0.12 + t * Math.PI * 0.76;
      pts.push(new THREE.Vector3(Math.cos(a) * 1.25, -Math.sin(a) * 0.92 + 0.35, Math.sin(t * Math.PI) * 0.25));
    }
    const curve = new THREE.CatmullRomCurve3(pts);
    const dummy = new THREE.Object3D();
    const up = new THREE.Vector3(0, 1, 0);

    for (let i = 0; i < linkCount; i++) {
      const u = i / (linkCount - 1);
      const p = curve.getPointAt(u);
      const tan = curve.getTangentAt(u).normalize();
      dummy.position.copy(p);
      const quat = new THREE.Quaternion().setFromUnitVectors(new THREE.Vector3(1, 0, 0), tan);
      dummy.quaternion.copy(quat);
      // Alternate twist to lock links seamlessly in curb lay-flat rhythm
      dummy.rotateOnAxis(new THREE.Vector3(1, 0, 0), i % 2 === 0 ? 0.42 : -0.42);
      dummy.rotateOnAxis(up, i % 2 === 0 ? 0.12 : -0.12);
      dummy.scale.setScalar(0.55);
      dummy.updateMatrix();
      mesh.setMatrixAt(i, dummy.matrix);
    }
    mesh.instanceMatrix.needsUpdate = true;
    return () => {
      geom.dispose();
      mat.dispose();
    };
  }, [geom, mat]);

  return (
    <group scale={scale}>
      <instancedMesh ref={meshRef} args={[geom, mat, linkCount]} castShadow receiveShadow />
      {/* Lobster clasp detail at ends */}
      <mesh position={[1.18, 0.04, 0.02]} rotation={[0, 0, -0.8]} material={mat} castShadow>
        <torusGeometry args={[0.09, 0.022, 12, 24]} />
      </mesh>
      <mesh position={[-1.18, 0.04, 0.02]} rotation={[0, 0, 0.8]} material={mat} castShadow>
        <cylinderGeometry args={[0.04, 0.032, 0.16, 16]} />
      </mesh>
    </group>
  );
}

/** 2. ROPE CHAIN — helically twisted multi-strands */
export function RopeChainModel({ scale = 1 }: { scale?: number }) {
  const mat = useMemo(() => createFineSilverMaterial(0.15), []);
  const strands = useMemo(() => {
    const out: THREE.TubeGeometry[] = [];
    const spinePts: THREE.Vector3[] = [];
    for (let i = 0; i <= 40; i++) {
      const t = i / 40;
      const a = Math.PI * 0.08 + t * Math.PI * 0.84;
      spinePts.push(new THREE.Vector3(Math.cos(a) * 1.18, -Math.sin(a) * 0.88 + 0.3, Math.sin(t * Math.PI) * 0.15));
    }
    const spine = new THREE.CatmullRomCurve3(spinePts);
    const frames = spine.computeFrenetFrames(140, false);

    for (let s = 0; s < 3; s++) {
      const phase = (s * Math.PI * 2) / 3;
      const pts: THREE.Vector3[] = [];
      for (let i = 0; i <= 140; i++) {
        const u = i / 140;
        const center = spine.getPointAt(u);
        const angle = u * Math.PI * 24 + phase;
        const r = 0.048;
        const offset = new THREE.Vector3()
          .addScaledVector(frames.normals[i], Math.cos(angle) * r)
          .addScaledVector(frames.binormals[i], Math.sin(angle) * r);
        pts.push(center.clone().add(offset));
      }
      out.push(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 220, 0.034, 12, false));
    }
    return out;
  }, []);

  useEffect(() => () => { strands.forEach((g) => g.dispose()); mat.dispose(); }, [strands, mat]);

  return (
    <group scale={scale}>
      {strands.map((g, i) => (
        <mesh key={i} geometry={g} material={mat} castShadow receiveShadow />
      ))}
    </group>
  );
}

/** Shared comfort-fit lathed band profile */
function buildComfortBandGeometry(innerR = 0.62, width = 0.28, thickness = 0.11): THREE.LatheGeometry {
  const pts: THREE.Vector2[] = [];
  const steps = 28;
  for (let i = 0; i <= steps; i++) {
    const a = (i / steps) * Math.PI * 2;
    const x = innerR + thickness * 0.5 + Math.cos(a) * thickness * 0.52;
    // Slight comfort curve inside, prouder dome outside
    const domed = Math.cos(a) > 0 ? Math.cos(a) * 0.018 : Math.cos(a) * 0.004;
    const y = Math.sin(a) * width * 0.5;
    pts.push(new THREE.Vector2(x + domed, y));
  }
  return new THREE.LatheGeometry(pts, 72);
}

/** 3. COMFORT-FIT BAND RING */
export function BandRingModel({ scale = 1 }: { scale?: number }) {
  const mat = useMemo(() => createFineSilverMaterial(0.13), []);
  const satinMat = useMemo(() => createAntiqueSilverMaterial(), []);
  const bandGeom = useMemo(() => buildComfortBandGeometry(0.62, 0.34, 0.12), []);
  const grooveGeom = useMemo(() => new THREE.TorusGeometry(0.752, 0.012, 12, 72), []);

  useEffect(() => () => { bandGeom.dispose(); grooveGeom.dispose(); mat.dispose(); satinMat.dispose(); }, [bandGeom, grooveGeom, mat, satinMat]);

  return (
    <group scale={scale} rotation={[0.55, 0.35, -0.18]}>
      <mesh geometry={bandGeom} material={mat} castShadow receiveShadow />
      <mesh geometry={grooveGeom} rotation={[Math.PI / 2, 0, 0]} position={[0, 0.085, 0]} material={satinMat} />
      <mesh geometry={grooveGeom} rotation={[Math.PI / 2, 0, 0]} position={[0, -0.085, 0]} material={satinMat} />
    </group>
  );
}

/** 4. PRONG-SET SOLITAIRE RING with multi-faceted stone */
export function SolitaireRingModel({ scale = 1 }: { scale?: number }) {
  const silverMat = useMemo(() => createFineSilverMaterial(0.12), []);
  const shankGeom = useMemo(() => buildComfortBandGeometry(0.58, 0.19, 0.1), []);
  const stoneGeom = useMemo(() => {
    // Brilliant-inspired faceted bicone crown + deeper pavilion
    const g = new THREE.CylinderGeometry(0.24, 0.02, 0.22, 8, 1);
    const crown = new THREE.CylinderGeometry(0.16, 0.25, 0.1, 8, 1);
    crown.translate(0, 0.16, 0);
    g.computeVertexNormals();
    return { pavilion: g, crown };
  }, []);

  const stoneMat = useMemo(
    () =>
      new THREE.MeshPhysicalMaterial({
        color: '#f8fbff',
        metalness: 0.05,
        roughness: 0.02,
        transmission: 0.92,
        thickness: 0.45,
        ior: 2.38,
        reflectivity: 1,
        clearcoat: 1,
      }),
    []
  );

  useEffect(() => () => {
    shankGeom.dispose();
    stoneGeom.pavilion.dispose();
    stoneGeom.crown.dispose();
    silverMat.dispose();
    stoneMat.dispose();
  }, [shankGeom, stoneGeom, silverMat, stoneMat]);

  const prongs = [0, 1, 2, 3, 4, 5].map((i) => {
    const a = (i / 6) * Math.PI * 2;
    return { x: Math.cos(a) * 0.225, z: Math.sin(a) * 0.225, rotY: -a };
  });

  return (
    <group scale={scale} rotation={[0.42, 0.45, 0]}>
      {/* Shank rotated upright so crown sits at top +Y */}
      <mesh geometry={shankGeom} rotation={[Math.PI / 2, 0, 0]} material={silverMat} castShadow receiveShadow />
      {/* Cathedral collar */}
      <group position={[0, 0.72, 0]}>
        <mesh position={[0, -0.02, 0]} rotation={[Math.PI / 2, 0, 0]} material={silverMat} castShadow>
          <torusGeometry args={[0.145, 0.028, 12, 32]} />
        </mesh>
        <mesh position={[0, 0.12, 0]} rotation={[Math.PI / 2, 0, 0]} material={silverMat} castShadow>
          <torusGeometry args={[0.225, 0.018, 10, 32]} />
        </mesh>
        {/* 6 sculpted prongs */}
        {prongs.map((pr, idx) => (
          <group key={idx} position={[pr.x * 0.75, 0.02, pr.z * 0.75]} rotation={[0, pr.rotY, -0.22]}>
            <mesh position={[0.04, 0.11, 0]} material={silverMat} castShadow>
              <cylinderGeometry args={[0.018, 0.026, 0.28, 10]} />
            </mesh>
            <mesh position={[0.04, 0.25, 0]} material={silverMat}>
              <capsuleGeometry args={[0.018, 0.02, 6, 10]} />
            </mesh>
          </group>
        ))}
        {/* Faceted solitaire stone */}
        <group position={[0, 0.11, 0]}>
          <mesh geometry={stoneGeom.pavilion} material={stoneMat} castShadow />
          <mesh geometry={stoneGeom.crown} material={stoneMat} castShadow />
        </group>
      </group>
    </group>
  );
}

/** 5. PAYAL — double fine chain with slit ghungroo bells and gentle sway */
export function PayalModel({ scale = 1, reducedMotion = false }: { scale?: number; reducedMotion?: boolean }) {
  const groupRef = useRef<THREE.Group>(null);
  const silverMat = useMemo(() => createFineSilverMaterial(0.15), []);
  const antiqueMat = useMemo(() => createAntiqueSilverMaterial(), []);

  const chains = useMemo(() => {
    const buildCurve = (yOff: number, zOff: number) => {
      const pts: THREE.Vector3[] = [];
      for (let i = 0; i <= 32; i++) {
        const t = i / 32;
        const a = Math.PI * 0.08 + t * Math.PI * 0.84;
        pts.push(new THREE.Vector3(Math.cos(a) * 1.28, -Math.sin(a) * 0.42 + yOff, Math.sin(t * Math.PI) * 0.22 + zOff));
      }
      return new THREE.CatmullRomCurve3(pts);
    };
    const c1 = buildCurve(0.28, 0.05);
    const c2 = buildCurve(0.18, -0.05);
    return {
      c1, c2,
      t1: new THREE.TubeGeometry(c1, 100, 0.022, 10, false),
      t2: new THREE.TubeGeometry(c2, 100, 0.018, 10, false),
    };
  }, []);

  // Lathed slit ghungroo bell profile
  const bellGeom = useMemo(() => {
    const pts = [
      new THREE.Vector2(0.012, 0.065),
      new THREE.Vector2(0.032, 0.055),
      new THREE.Vector2(0.056, 0.022),
      new THREE.Vector2(0.062, -0.005),
      new THREE.Vector2(0.048, -0.042),
      new THREE.Vector2(0.022, -0.062),
      new THREE.Vector2(0.008, -0.064),
    ];
    return new THREE.LatheGeometry(pts, 18, 0, Math.PI * 1.88); // subtle slit gap!
  }, []);

  const bellPositions = useMemo(() => {
    const arr: { pos: THREE.Vector3; rot: number }[] = [];
    for (let i = 0; i < 11; i++) {
      const u = 0.09 + (i / 10) * 0.82;
      const p = chains.c2.getPointAt(u);
      arr.push({ pos: p.clone().add(new THREE.Vector3(0, -0.095, 0)), rot: (i - 5) * 0.14 });
    }
    return arr;
  }, [chains]);

  useFrame(({ clock }) => {
    if (!groupRef.current || reducedMotion) return;
    groupRef.current.rotation.z = Math.sin(clock.getElapsedTime() * 1.35) * 0.03;
    groupRef.current.rotation.x = Math.cos(clock.getElapsedTime() * 0.9) * 0.035;
  });

  useEffect(() => () => {
    chains.t1.dispose(); chains.t2.dispose(); bellGeom.dispose(); silverMat.dispose(); antiqueMat.dispose();
  }, [chains, bellGeom, silverMat, antiqueMat]);

  return (
    <group ref={groupRef} scale={scale}>
      <mesh geometry={chains.t1} material={silverMat} castShadow receiveShadow />
      <mesh geometry={chains.t2} material={antiqueMat} castShadow receiveShadow />
      {/* S-hook clasp terminals */}
      <mesh position={[1.24, 0.16, 0.02]} material={silverMat} castShadow>
        <torusGeometry args={[0.07, 0.018, 10, 20]} />
      </mesh>
      <mesh position={[-1.24, 0.16, 0.02]} material={silverMat} castShadow>
        <torusGeometry args={[0.07, 0.018, 10, 20]} />
      </mesh>
      {/* Ghungroo bells with equatorial slit & jump rings */}
      {bellPositions.map((b, i) => (
        <group key={i} position={b.pos} rotation={[0, b.rot * 2, b.rot]}>
          <mesh position={[0, 0.078, 0]} material={silverMat}>
            <torusGeometry args={[0.022, 0.007, 8, 14]} />
          </mesh>
          <mesh geometry={bellGeom} material={silverMat} castShadow receiveShadow />
          <mesh position={[0, -0.002, 0]} rotation={[Math.PI / 2, 0, 0]} material={antiqueMat}>
            <torusGeometry args={[0.06, 0.007, 8, 18]} />
          </mesh>
        </group>
      ))}
    </group>
  );
}

/** 6. KADA — open cuff with rounded ends and engraved Indian bump texture */
export function KadaModel({ scale = 1 }: { scale?: number }) {
  const bump = useMemo(() => createEngravingBumpTexture(), []);
  const mat = useMemo(
    () =>
      new THREE.MeshStandardMaterial({
        color: '#DFE3E9',
        metalness: 1,
        roughness: 0.2,
        bumpMap: bump,
        bumpScale: 0.032,
        envMapIntensity: 1.4,
      }),
    [bump]
  );

  const cuffGeom = useMemo(() => {
    const pts: THREE.Vector3[] = [];
    for (let i = 0; i <= 48; i++) {
      const a = Math.PI * 0.2 + (i / 48) * Math.PI * 1.6;
      pts.push(new THREE.Vector3(Math.cos(a) * 0.88, Math.sin(a) * 0.82, 0));
    }
    const curve = new THREE.CatmullRomCurve3(pts);
    return new THREE.TubeGeometry(curve, 96, 0.105, 24, false);
  }, []);

  const endPts = useMemo(() => {
    const a1 = Math.PI * 0.2;
    const a2 = Math.PI * 1.8;
    return [
      new THREE.Vector3(Math.cos(a1) * 0.88, Math.sin(a1) * 0.82, 0),
      new THREE.Vector3(Math.cos(a2) * 0.88, Math.sin(a2) * 0.82, 0),
    ];
  }, []);

  useEffect(() => () => { cuffGeom.dispose(); bump.dispose(); mat.dispose(); }, [cuffGeom, bump, mat]);

  return (
    <group scale={scale} rotation={[0.48, -0.35, Math.PI * 0.5]}>
      <mesh geometry={cuffGeom} material={mat} castShadow receiveShadow />
      {endPts.map((pt, i) => (
        <group key={i} position={pt} rotation={[0, 0, i === 0 ? -0.9 : 0.9]}>
          <mesh material={mat} castShadow>
            <capsuleGeometry args={[0.125, 0.06, 12, 24]} />
          </mesh>
          <mesh position={[0, 0.08, 0]} rotation={[Math.PI / 2, 0, 0]} material={mat}>
            <torusGeometry args={[0.128, 0.02, 10, 24]} />
          </mesh>
        </group>
      ))}
    </group>
  );
}

/** 7. NECKLACE — draped fine chain with ornate teardrop pendant and hanging drops */
export function NecklaceModel({ scale = 1 }: { scale?: number }) {
  const silverMat = useMemo(() => createFineSilverMaterial(0.13), []);
  const antiqueMat = useMemo(() => createAntiqueSilverMaterial(), []);
  const gemMat = useMemo(
    () =>
      new THREE.MeshPhysicalMaterial({
        color: '#8E2E49', // Royal maroon accent drop stone
        metalness: 0.1,
        roughness: 0.06,
        transmission: 0.55,
        thickness: 0.25,
        ior: 1.76,
      }),
    []
  );

  const chainGeom = useMemo(() => {
    const pts: THREE.Vector3[] = [];
    for (let i = 0; i <= 40; i++) {
      const t = i / 40;
      const a = t * Math.PI;
      pts.push(new THREE.Vector3(Math.cos(a) * 0.95, 0.85 - Math.sin(a) * 1.15, Math.sin(a) * 0.16));
    }
    return new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 120, 0.024, 12, false);
  }, []);

  const pendantShape = useMemo(() => {
    const s = new THREE.Shape();
    s.moveTo(0, 0.28);
    s.bezierCurveTo(0.24, 0.08, 0.22, -0.22, 0, -0.32);
    s.bezierCurveTo(-0.22, -0.22, -0.24, 0.08, 0, 0.28);
    return new THREE.ExtrudeGeometry(s, { depth: 0.055, bevelEnabled: true, bevelThickness: 0.02, bevelSize: 0.018, bevelSegments: 5 });
  }, []);

  const dropGeom = useMemo(() => {
    const pts = [
      new THREE.Vector2(0.008, 0.09),
      new THREE.Vector2(0.042, 0.0),
      new THREE.Vector2(0.028, -0.05),
      new THREE.Vector2(0.004, -0.08),
    ];
    return new THREE.LatheGeometry(pts, 18);
  }, []);

  useEffect(() => () => {
    chainGeom.dispose(); pendantShape.dispose(); dropGeom.dispose(); silverMat.dispose(); antiqueMat.dispose(); gemMat.dispose();
  }, [chainGeom, pendantShape, dropGeom, silverMat, antiqueMat, gemMat]);

  return (
    <group scale={scale} position={[0, 0.15, 0]}>
      <mesh geometry={chainGeom} material={silverMat} castShadow receiveShadow />
      {/* Secondary decorative collar curve */}
      <mesh position={[0, -0.26, 0.14]} rotation={[0.1, 0, Math.PI]} material={antiqueMat} castShadow>
        <torusGeometry args={[0.42, 0.014, 10, 40, Math.PI]} />
      </mesh>
      {/* Ornate teardrop pendant */}
      <group position={[0, -0.58, 0.14]}>
        <mesh position={[0, 0.31, 0.02]} material={silverMat}>
          <torusGeometry args={[0.065, 0.016, 10, 20]} />
        </mesh>
        <mesh geometry={pendantShape} position={[0, 0, -0.025]} material={silverMat} castShadow receiveShadow />
        {/* Bezel accent stone */}
        <mesh position={[0, -0.04, 0.055]} rotation={[Math.PI / 2, 0, 0]} material={silverMat}>
          <cylinderGeometry args={[0.105, 0.12, 0.04, 24]} />
        </mesh>
        <mesh position={[0, -0.04, 0.075]} scale={[0.85, 1.05, 0.55]} material={gemMat}>
          <octahedronGeometry args={[0.1, 2]} />
        </mesh>
        {/* 3 hanging silver drops */}
        {[-0.14, 0, 0.14].map((x, idx) => (
          <mesh key={idx} position={[x, idx === 1 ? -0.42 : -0.35, 0.01]} geometry={dropGeom} material={silverMat} castShadow />
        ))}
      </group>
    </group>
  );
}

/** 8. POOJA DIYA — lathed sacred silver oil lamp with sculpted spout & glowing wick */
export function PoojaDiyaModel({ scale = 1 }: { scale?: number }) {
  const silverMat = useMemo(() => createFineSilverMaterial(0.16), []);
  const antiqueMat = useMemo(() => createAntiqueSilverMaterial(), []);

  const bowlGeom = useMemo(() => {
    const pts = [
      new THREE.Vector2(0.0, 0.0),
      new THREE.Vector2(0.42, 0.0),
      new THREE.Vector2(0.46, 0.05),
      new THREE.Vector2(0.28, 0.14),
      new THREE.Vector2(0.24, 0.24),
      new THREE.Vector2(0.56, 0.34),
      new THREE.Vector2(0.84, 0.48),
      new THREE.Vector2(0.9, 0.54),
      new THREE.Vector2(0.82, 0.56),
      new THREE.Vector2(0.58, 0.4),
      new THREE.Vector2(0.18, 0.29),
      new THREE.Vector2(0.0, 0.29),
    ];
    const g = new THREE.LatheGeometry(pts, 48);
    // Pull front +Z rim gently outward to sculpt authentic diya spout beak
    const pos = g.attributes.position;
    for (let i = 0; i < pos.count; i++) {
      const x = pos.getX(i);
      const y = pos.getY(i);
      const z = pos.getZ(i);
      if (z > 0.32 && y > 0.34) {
        const factor = Math.max(0, 1 - Math.abs(x) / 0.55);
        pos.setZ(i, z + factor * factor * 0.46);
        pos.setY(i, y + factor * 0.06);
      }
    }
    g.computeVertexNormals();
    return g;
  }, []);

  const flameMat = useMemo(
    () =>
      new THREE.MeshBasicMaterial({
        color: '#FFD07A',
      }),
    []
  );

  useEffect(() => () => { bowlGeom.dispose(); silverMat.dispose(); antiqueMat.dispose(); flameMat.dispose(); }, [bowlGeom, silverMat, antiqueMat, flameMat]);

  return (
    <group scale={scale} position={[0, -0.32, 0]}>
      <mesh geometry={bowlGeom} material={silverMat} castShadow receiveShadow />
      {/* Engraved base pedestal ring */}
      <mesh position={[0, 0.07, 0]} rotation={[Math.PI / 2, 0, 0]} material={antiqueMat}>
        <torusGeometry args={[0.38, 0.025, 10, 48]} />
      </mesh>
      {/* Inner oil sheen disc */}
      <mesh position={[0, 0.36, 0]} rotation={[-Math.PI / 2, 0, 0]}>
        <circleGeometry args={[0.48, 36]} />
        <meshStandardMaterial color="#b07c2a" metalness={0.35} roughness={0.08} transparent opacity={0.65} />
      </mesh>
      {/* Sacred subtle flame at the spout tip */}
      <mesh position={[0, 0.62, 1.05]} scale={[0.75, 1.5, 0.75]} material={flameMat}>
        <coneGeometry args={[0.065, 0.14, 16]} />
      </mesh>
      <pointLight position={[0, 0.75, 1.05]} intensity={1.8} distance={3.5} color="#FFBE55" />
    </group>
  );
}

export function JewelleryModel({ type, scale = 1, reducedMotion = false }: { type: ModelType; scale?: number; reducedMotion?: boolean }) {
  switch (type) {
    case 'curb-chain': return <CurbChainModel scale={scale} />;
    case 'rope-chain': return <RopeChainModel scale={scale} />;
    case 'band-ring': return <BandRingModel scale={scale} />;
    case 'solitaire-ring': return <SolitaireRingModel scale={scale} />;
    case 'payal': return <PayalModel scale={scale} reducedMotion={reducedMotion} />;
    case 'kada': return <KadaModel scale={scale} />;
    case 'necklace': return <NecklaceModel scale={scale} />;
    case 'pooja-diya': return <PoojaDiyaModel scale={scale} />;
    default: return <SolitaireRingModel scale={scale} />;
  }
}
