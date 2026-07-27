"use client";

import {
  useCallback,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { Canvas, useFrame } from "@react-three/fiber";
import { AdaptiveDpr, PerformanceMonitor } from "@react-three/drei";
import { Bloom, EffectComposer, Vignette } from "@react-three/postprocessing";
import * as THREE from "three";
import { useSessionPhase, phaseVisual } from "@/lib/session-phase";

/**
 * The core: a session rendered as an object.
 *
 * Every visual channel is bound to something the docs actually model —
 * colour to the phase, agitation to risk, the guardian ring to per-contact
 * delivery outcome, the particle field to location confidence. Nothing here
 * is decoration for its own sake (docs/UI_DESIGN_SYSTEM.md).
 */

const GUARDIAN_COUNT = 5;

/**
 * Media query as an external store, so there is no setState-in-effect and no
 * first-paint flash of the wrong value.
 */
function useMediaQuery(query: string) {
  const subscribe = useCallback(
    (onChange: () => void) => {
      const list = window.matchMedia(query);
      list.addEventListener("change", onChange);
      return () => list.removeEventListener("change", onChange);
    },
    [query],
  );

  return useSyncExternalStore(
    subscribe,
    () => window.matchMedia(query).matches,
    () => false, // server: assume no preference, then hydrate to the real value
  );
}

/**
 * Deterministic PRNG (mulberry32). Random point clouds must not be generated
 * with Math.random() during render — the result has to be stable across
 * server and client and across re-renders.
 */
function makeRandom(seed: number) {
  let a = seed;
  return () => {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function SessionCore({ reduced }: { reduced: boolean }) {
  const { phase } = useSessionPhase();
  const visual = phaseVisual[phase];

  const shell = useRef<THREE.Mesh>(null);
  const inner = useRef<THREE.Mesh>(null);
  const halo = useRef<THREE.Mesh>(null);
  const group = useRef<THREE.Group>(null);

  // Colours are lerped rather than snapped, so a transition reads as a
  // transition. The target is always an exact token from the app theme.
  const current = useRef(new THREE.Color(phaseVisual.idle.color));
  const target = useMemo(() => new THREE.Color(visual.color), [visual.color]);
  const agitation = useRef(visual.agitation);
  const pulse = useRef(visual.pulse);

  useFrame((state, delta) => {
    const d = Math.min(delta, 0.05);
    current.current.lerp(target, reduced ? 1 : d * 3.2);
    agitation.current = THREE.MathUtils.lerp(
      agitation.current,
      visual.agitation,
      reduced ? 1 : d * 2.6,
    );
    pulse.current = THREE.MathUtils.lerp(
      pulse.current,
      visual.pulse,
      reduced ? 1 : d * 2.6,
    );

    const t = reduced ? 0 : state.clock.elapsedTime;
    const beat = 1 + Math.sin(t * pulse.current) * 0.035 * (0.4 + agitation.current);

    if (shell.current) {
      shell.current.rotation.y += d * (0.12 + agitation.current * 0.5);
      shell.current.rotation.x += d * (0.05 + agitation.current * 0.2);
      shell.current.scale.setScalar(beat);
      const mat = shell.current.material as THREE.MeshBasicMaterial;
      mat.color.copy(current.current);
      mat.opacity = 0.18 + agitation.current * 0.22;
    }

    if (inner.current) {
      inner.current.rotation.y -= d * (0.2 + agitation.current * 0.35);
      inner.current.scale.setScalar(beat * 0.98);
      const mat = inner.current.material as THREE.MeshStandardMaterial;
      mat.color.copy(current.current);
      mat.emissive.copy(current.current);
      // Kept low: the core is a backdrop, not a light source competing with copy.
      mat.emissiveIntensity = 0.14 + agitation.current * 0.4;
    }

    if (halo.current) {
      const spread = 1 + Math.sin(t * pulse.current * 0.6) * 0.06;
      halo.current.scale.setScalar(spread);
      halo.current.rotation.z += d * 0.16;
      const mat = halo.current.material as THREE.MeshBasicMaterial;
      mat.color.copy(current.current);
      mat.opacity = 0.1 + agitation.current * 0.18;
    }

    if (group.current && !reduced) {
      // Very slight drift. Enough to feel alive, not enough to distract.
      group.current.position.y = Math.sin(t * 0.5) * 0.06;
      group.current.rotation.z = Math.sin(t * 0.3) * 0.03;
    }
  });

  return (
    <group ref={group}>
      <mesh ref={inner}>
        <icosahedronGeometry args={[0.92, 3]} />
        <meshStandardMaterial
          color={visual.color}
          emissive={visual.color}
          emissiveIntensity={0.6}
          roughness={0.28}
          metalness={0.55}
          flatShading
        />
      </mesh>

      <mesh ref={shell}>
        <icosahedronGeometry args={[1.55, 1]} />
        <meshBasicMaterial
          color={visual.color}
          wireframe
          transparent
          opacity={0.24}
        />
      </mesh>

      <mesh ref={halo} rotation={[Math.PI / 2.4, 0, 0]}>
        <torusGeometry args={[2.35, 0.012, 8, 128]} />
        <meshBasicMaterial color={visual.color} transparent opacity={0.16} />
      </mesh>
    </group>
  );
}

/**
 * Five trusted contacts on a ring. Delivery is per-contact and the states
 * are not interchangeable: SENT is not DELIVERED, and a failure stays
 * visibly grey rather than being smoothed into the success colour.
 */
function GuardianRing({ reduced }: { reduced: boolean }) {
  const { phase } = useSessionPhase();
  const group = useRef<THREE.Group>(null);
  const nodes = useRef<(THREE.Mesh | null)[]>([]);

  const seats = useMemo(
    () =>
      Array.from({ length: GUARDIAN_COUNT }, (_, i) => {
        const angle = (i / GUARDIAN_COUNT) * Math.PI * 2;
        return new THREE.Vector3(
          Math.cos(angle) * 3.1,
          Math.sin(angle) * 0.55,
          Math.sin(angle) * 3.1,
        );
      }),
    [],
  );

  useFrame((state, delta) => {
    const d = Math.min(delta, 0.05);
    const t = reduced ? 0 : state.clock.elapsedTime;
    if (group.current) group.current.rotation.y += d * 0.13;

    nodes.current.forEach((node, i) => {
      if (!node) return;
      const mat = node.material as THREE.MeshStandardMaterial;

      // Per-contact outcome. Deliberately mixed during degraded: PARTIAL is
      // a real aggregate state, so some contacts read failed and stay failed.
      let colour = "#2d4656";
      let intensity = 0.15;
      let scale = 0.075;

      if (phase === "countdown") {
        colour = "#61727b";
        intensity = 0.3;
      } else if (phase === "active") {
        colour = "#ffc15a";
        intensity = 0.8 + Math.sin(t * 5 + i) * 0.3;
        scale = 0.09;
      } else if (phase === "branching") {
        const reached = Math.sin(t * 2.2 + i * 1.4) > -0.2;
        colour = reached ? "#83b7d8" : "#61727b";
        intensity = reached ? 1.2 : 0.2;
        scale = reached ? 0.1 : 0.07;
      } else if (phase === "degraded") {
        const failed = i % 2 === 0;
        colour = failed ? "#61727b" : "#55d19f";
        intensity = failed ? 0.12 : 0.9;
        scale = failed ? 0.06 : 0.095;
      } else if (phase === "resolved") {
        colour = "#55d19f";
        intensity = 0.7;
        scale = 0.085;
      }

      mat.color.lerp(new THREE.Color(colour), reduced ? 1 : d * 4);
      mat.emissive.lerp(new THREE.Color(colour), reduced ? 1 : d * 4);
      mat.emissiveIntensity = THREE.MathUtils.lerp(
        mat.emissiveIntensity,
        intensity,
        reduced ? 1 : d * 4,
      );
      const bob = reduced ? 0 : Math.sin(t * 1.3 + i) * 0.08;
      node.position.set(seats[i].x, seats[i].y + bob, seats[i].z);
      node.scale.setScalar(
        THREE.MathUtils.lerp(node.scale.x, scale, reduced ? 1 : d * 4),
      );
    });
  });

  return (
    <group ref={group}>
      {seats.map((seat, i) => (
        <mesh
          key={i}
          ref={(node) => {
            nodes.current[i] = node;
          }}
          position={seat}
        >
          <sphereGeometry args={[1, 16, 16]} />
          <meshStandardMaterial
            color="#2d4656"
            emissive="#2d4656"
            emissiveIntensity={0.2}
            roughness={0.3}
            metalness={0.4}
          />
        </mesh>
      ))}
    </group>
  );
}

/**
 * Location confidence as a particle field. Tight cloud = CURRENT fix.
 * Wide, drifting cloud = STALE or LOW_ACCURACY. The field never collapses
 * to a false point when the fix is unavailable.
 */
function LocationField({
  count,
  reduced,
}: {
  count: number;
  reduced: boolean;
}) {
  const { phase } = useSessionPhase();
  const points = useRef<THREE.Points>(null);
  const spread = useRef(1);

  const { positions, seeds } = useMemo(() => {
    const random = makeRandom(0x4b41_5641); // "KAVA"
    const positions = new Float32Array(count * 3);
    const seeds = new Float32Array(count);
    for (let i = 0; i < count; i += 1) {
      // Even-ish spherical shell distribution.
      const theta = Math.acos(2 * random() - 1);
      const phi = random() * Math.PI * 2;
      const radius = 3.4 + random() * 3.2;
      positions[i * 3] = Math.sin(theta) * Math.cos(phi) * radius;
      positions[i * 3 + 1] = Math.cos(theta) * radius * 0.6;
      positions[i * 3 + 2] = Math.sin(theta) * Math.sin(phi) * radius;
      seeds[i] = random();
    }
    return { positions, seeds };
  }, [count]);

  const base = useMemo(() => positions.slice(), [positions]);

  useFrame((state, delta) => {
    const d = Math.min(delta, 0.05);
    const t = reduced ? 0 : state.clock.elapsedTime;

    const targetSpread =
      phase === "degraded" ? 1.5 : phase === "resolved" ? 0.82 : phase === "active" ? 0.88 : 1;
    spread.current = THREE.MathUtils.lerp(
      spread.current,
      targetSpread,
      reduced ? 1 : d * 1.8,
    );

    const geometry = points.current?.geometry;
    const attr = geometry?.getAttribute("position") as
      | THREE.BufferAttribute
      | undefined;
    if (attr) {
      const array = attr.array as Float32Array;
      for (let i = 0; i < count; i += 1) {
        const wobble = reduced ? 0 : Math.sin(t * 0.6 + seeds[i] * 12) * 0.12;
        array[i * 3] = base[i * 3] * spread.current + wobble;
        array[i * 3 + 1] = base[i * 3 + 1] * spread.current + wobble * 0.6;
        array[i * 3 + 2] = base[i * 3 + 2] * spread.current - wobble;
      }
      attr.needsUpdate = true;
    }

    if (points.current) {
      points.current.rotation.y += d * 0.035;
      const mat = points.current.material as THREE.PointsMaterial;
      const colour =
        phase === "degraded"
          ? "#61727b"
          : phase === "resolved"
            ? "#55d19f"
            : phase === "active" || phase === "branching"
              ? "#ff8a5f"
              : "#83b7d8";
      mat.color.lerp(new THREE.Color(colour), reduced ? 1 : d * 3);
      mat.opacity = phase === "degraded" ? 0.3 : 0.5;
    }
  });

  return (
    <points ref={points}>
      <bufferGeometry>
        <bufferAttribute
          attach="attributes-position"
          args={[positions, 3]}
          count={count}
        />
      </bufferGeometry>
      <pointsMaterial
        size={0.032}
        color="#83b7d8"
        transparent
        opacity={0.5}
        sizeAttenuation
        depthWrite={false}
      />
    </points>
  );
}

function Rig({ reduced }: { reduced: boolean }) {
  useFrame((state, delta) => {
    if (reduced) return;
    // Gentle parallax toward the pointer. Camera never leaves the core.
    const { camera, pointer } = state;
    camera.position.x = THREE.MathUtils.lerp(
      camera.position.x,
      pointer.x * 0.85,
      Math.min(delta, 0.05) * 1.6,
    );
    camera.position.y = THREE.MathUtils.lerp(
      camera.position.y,
      0.35 + pointer.y * 0.5,
      Math.min(delta, 0.05) * 1.6,
    );
    camera.lookAt(0, 0, 0);
  });
  return null;
}

export function Scene() {
  const reduced = useMediaQuery("(prefers-reduced-motion: reduce)");
  const compact = useMediaQuery("(max-width: 768px)");

  // Quality floor is adjusted by PerformanceMonitor; the compact default is
  // just the starting point.
  const [dprScale, setDprScale] = useState(1);

  const count = compact ? 380 : 900;
  const baseDpr = compact ? 1.1 : 1.5;
  const dpr = Math.max(1, baseDpr * dprScale);

  // On narrow screens there is no free column. Push the object well back and
  // below the copy block so text stays legible.
  const offset: [number, number, number] = compact
    ? [0, -1.9, -5.5]
    : [2.5, 0, 0];

  return (
    <Canvas
      dpr={dpr}
      gl={{ antialias: true, alpha: true, powerPreference: "high-performance" }}
      camera={{ position: [0, 0.35, 7.6], fov: 42 }}
      // Static frames when the OS asks for less motion.
      frameloop={reduced ? "demand" : "always"}
    >
      <PerformanceMonitor
        onDecline={() => setDprScale(0.7)}
        onIncline={() => setDprScale(1)}
      />
      <AdaptiveDpr pixelated />

      {/*
        No scene background: the canvas stays transparent so html's --color-void
        is the single source of the page base. Painting an opaque background
        here would sit above html and get sampled by the panels' backdrop-blur,
        washing out body copy.
      */}
      <fog attach="fog" args={["#071017", 8, 17]} />

      <ambientLight intensity={0.35} />
      <directionalLight position={[4, 5, 4]} intensity={0.7} color="#b9d7e8" />
      <pointLight position={[-5, -2, -3]} intensity={12} color="#78c4a8" distance={14} />

      {/*
        Offset to the right so the session object occupies the empty half of
        the layout rather than sitting under the copy column. The particle
        field still spans the full frame.
      */}
      <group position={offset}>
        <SessionCore reduced={reduced} />
        <GuardianRing reduced={reduced} />
      </group>
      <LocationField count={count} reduced={reduced} />
      <Rig reduced={reduced} />

      <EffectComposer enableNormalPass={false}>
        <Bloom
          intensity={0.34}
          luminanceThreshold={0.62}
          luminanceSmoothing={0.28}
          mipmapBlur
        />
        <Vignette eskil={false} offset={0.24} darkness={0.82} />
      </EffectComposer>
    </Canvas>
  );
}
