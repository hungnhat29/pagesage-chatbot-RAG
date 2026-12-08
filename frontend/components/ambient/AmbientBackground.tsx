'use client'
// Nền 3D "quả cầu mờ" cho mọi trang trừ trang giới thiệu.
// Mỗi quả cầu là một billboard (2 tam giác) với shader giả khối cầu: pháp tuyến tính từ toạ độ đĩa,
// màu chuyển 2 tông, viền fresnel sáng, đốm phản chiếu mềm, và mép mờ dần theo độ sâu (giả depth-of-field).
// Rẻ hơn nhiều so với hình cầu thật + hậu kỳ DOF: 9 quả cầu = 18 tam giác, 1 lần vẽ mỗi quả.
import { useEffect, useMemo, useRef, useState } from 'react'
import { Canvas, useFrame, useThree } from '@react-three/fiber'
import { PerformanceMonitor } from '@react-three/drei'
import * as THREE from 'three'

export type Orb = {
  pos: [number, number, number]; r: number; a: string; b: string; dir: number; blur: number; drift: number; seed: number
}

// Bảng màu: 4 màu gốc + màu phối (DESIGN.md v2.1). a = tông sáng, b = tông đậm.
export const ORBS: Orb[] = [
  { pos: [-6.2, 3.2, -6], r: 2.6, a: '#FBE7A1', b: '#7CC394', dir: 0.7, blur: 0.5, drift: 0.6, seed: 1 },
  { pos: [6.6, 2.8, -7], r: 3.4, a: '#FCEBB0', b: '#6DB58A', dir: 2.3, blur: 0.65, drift: 0.45, seed: 2 },
  { pos: [-1.9, 2.9, -3.2], r: 0.95, a: '#FBE7A1', b: '#7DBE86', dir: 0.9, blur: 0.08, drift: 0.9, seed: 3 },
  { pos: [2.5, 1.6, -2.4], r: 0.75, a: '#FDF1C8', b: '#D9A54A', dir: 1.6, blur: 0.04, drift: 1.0, seed: 4 },
  { pos: [-5.4, -3.0, -4.5], r: 2.4, a: '#F6E7A8', b: '#6DB58A', dir: 0.3, blur: 0.32, drift: 0.7, seed: 5 },
  { pos: [4.6, -2.4, -3.0], r: 1.25, a: '#FBE7A1', b: '#7CC394', dir: 2.6, blur: 0.12, drift: 0.8, seed: 6 },
  { pos: [0.4, -4.4, -6.5], r: 2.3, a: '#FCEBB0', b: '#9CC48A', dir: 1.2, blur: 0.5, drift: 0.55, seed: 7 },
]

const vert = /* glsl */ `
varying vec2 vUv;
void main() {
  vUv = (uv * 2.0 - 1.0) * 1.15; // quad rộng hơn khối cầu 15% để mép mờ không bị cắt
  // billboard: luôn quay mặt về camera
  vec4 mv = modelViewMatrix * vec4(0.0, 0.0, 0.0, 1.0);
  vec2 scale = vec2(length(modelMatrix[0].xyz), length(modelMatrix[1].xyz));
  mv.xy += position.xy * scale;
  gl_Position = projectionMatrix * mv;
}`

const frag = /* glsl */ `
uniform vec3 uA; uniform vec3 uB; uniform float uDir; uniform float uBlur; uniform float uOpacity;
varying vec2 vUv;
void main() {
  float d = length(vUv);
  float edge = mix(0.012, 0.22, uBlur);           // mép mờ: xa = mờ hơn
  float alpha = 1.0 - smoothstep(1.0 - edge, 1.0 + edge * 0.35, d);
  if (alpha <= 0.002) discard;
  float z = sqrt(max(0.0, 1.0 - min(d, 1.0) * min(d, 1.0)));
  vec3 n = normalize(vec3(vUv, z));
  vec2 g = vec2(cos(uDir), sin(uDir));
  float t = clamp(0.5 + 0.5 * dot(vUv, g), 0.0, 1.0);  // chuyển tông theo hướng
  vec3 col = mix(uA, uB, smoothstep(0.05, 0.95, t));
  vec3 L = normalize(vec3(-0.45, 0.6, 0.66));
  float diff = clamp(dot(n, L), 0.0, 1.0);
  col *= 0.92 + 0.14 * diff;
  float fres = pow(1.0 - z, 2.2);                    // viền sáng kiểu kính
  col = mix(col, uA * 1.08, fres * 0.55);
  float spec = pow(clamp(dot(reflect(-L, n), vec3(0.0, 0.0, 1.0)), 0.0, 1.0), 18.0);
  col += vec3(1.0, 0.98, 0.92) * spec * 0.28 * (1.0 - uBlur);
  gl_FragColor = vec4(col, alpha * uOpacity);
}`

function OrbMesh({ o, t0, still }: { o: Orb; t0: number; still: boolean }) {
  const ref = useRef<THREE.Mesh>(null)
  const mat = useMemo(() => new THREE.ShaderMaterial({
    vertexShader: vert, fragmentShader: frag, transparent: true, depthWrite: false,
    uniforms: {
      uA: { value: new THREE.Color(o.a) }, uB: { value: new THREE.Color(o.b) },
      uDir: { value: o.dir }, uBlur: { value: o.blur }, uOpacity: { value: 1 },
    },
  }), [o])
  useEffect(() => () => mat.dispose(), [mat])
  useFrame(({ clock }) => {
    const m = ref.current
    if (!m) return
    const t = still ? 0 : (clock.elapsedTime + t0) * 0.08 * o.drift
    m.position.set(o.pos[0] + Math.sin(t + o.seed) * 0.35, o.pos[1] + Math.cos(t * 0.8 + o.seed * 1.7) * 0.28, o.pos[2])
  })
  return (
    <mesh ref={ref} position={o.pos} scale={[o.r, o.r, 1]} material={mat} renderOrder={-Math.round(o.pos[2] * 10)}>
      <planeGeometry args={[2.3, 2.3]} />
    </mesh>
  )
}

/** Khóa nhịp vẽ ~30 khung/giây, dừng khi tab ẩn hoặc giảm chuyển động. */
function Ticker({ fps, paused }: { fps: number; paused: boolean }) {
  const { invalidate } = useThree()
  useEffect(() => {
    if (paused) { invalidate(); return }
    let id = 0, last = 0
    const loop = (now: number) => {
      id = requestAnimationFrame(loop)
      if (document.visibilityState !== 'visible') return
      if (now - last >= 1000 / fps) { last = now; invalidate() }
    }
    id = requestAnimationFrame(loop)
    return () => cancelAnimationFrame(id)
  }, [fps, paused, invalidate])
  return null
}

function Parallax({ enabled }: { enabled: boolean }) {
  const { camera, pointer } = useThree()
  useFrame(() => {
    if (!enabled) return
    camera.position.x += (pointer.x * 0.35 - camera.position.x) * 0.04
    camera.position.y += (pointer.y * 0.22 - camera.position.y) * 0.04
    camera.lookAt(0, 0, -5)
  })
  return null
}

export function AmbientScene({ still = false }: { still?: boolean }) {
  return (
    <>
      {ORBS.map((o, i) => <OrbMesh key={i} o={o} t0={i * 7.3} still={still} />)}
      <Ticker fps={30} paused={still} />
      <Parallax enabled={!still} />
    </>
  )
}

/**
 * Đặt một lần trong layout của nhóm route ứng dụng (không phải trang giới thiệu).
 * Cố định sau mọi nội dung, không nhận chuột, nền gradient CSS hiện ngay cả khi chưa có WebGL.
 */
export type AmbientMode = 'on' | 'still' | 'off'

export function AmbientBackground({ mode = 'on', reduced = false }: { mode?: AmbientMode; reduced?: boolean }) {
  const [weak, setWeak] = useState(false) // máy yếu: tự về nền CSS tĩnh
  const show = mode !== 'off' && !weak
  return (
    <div className="amb-root" aria-hidden="true">
      {show && (
        <Canvas className="amb-canvas" flat frameloop="demand" dpr={[0.75, 1]} gl={{ antialias: false, alpha: true, powerPreference: 'low-power' }}
          camera={{ fov: 40, position: [0, 0, 6], near: 0.1, far: 40 }} eventSource={typeof document !== 'undefined' ? document.body : undefined} eventPrefix="client">
          <PerformanceMonitor flipflops={3} bounds={() => [20, Infinity]} onFallback={() => setWeak(true)} />
          <AmbientScene still={reduced || mode === 'still'} />
        </Canvas>
      )}
    </div>
  )
}

export const AMBIENT_CSS = `
.amb-root{position:fixed;inset:0;z-index:0;pointer-events:none;
  background:
    radial-gradient(60% 55% at 12% 8%, #FBF1CF 0%, rgba(251,241,207,0) 70%),
    radial-gradient(55% 60% at 92% 95%, #BFE3C6 0%, rgba(191,227,198,0) 70%),
    linear-gradient(135deg, #FBF1CF 0%, #EEF4DF 45%, #CFE8D2 100%)}
.amb-canvas{position:absolute!important;inset:0}
`
