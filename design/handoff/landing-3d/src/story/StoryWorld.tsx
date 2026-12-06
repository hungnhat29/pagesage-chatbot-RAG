// Cảnh 3D cho trang kể chuyện: camera và độ nhấn của từng vật đều là hàm liên tục của tiến độ cuộn p (0..N-1).
// Không có bước nhảy: giữa hai bước, camera nội suy (smoothstep) rồi được giảm chấn theo thời gian.
import { createContext, Suspense, useCallback, useContext, useEffect, useMemo, useRef, type MutableRefObject } from 'react'
import { useFrame, useThree } from '@react-three/fiber'
import { Instance, Instances, Line, RoundedBox, Text } from '@react-three/drei'
import * as THREE from 'three'
import { SECTIONS, SLIDES, type Slide } from '../mapData'
import { rng } from '../paper'
import { computeWorld, W } from '../World'
import { STEPS, type Step } from './data'
import { configureTextBuilder } from 'troika-three-text'

// Dựng chữ ở luồng chính: CSP của trang nhúng có thể chặn importScripts(blob:) trong worker của troika.
configureTextBuilder({ useWorker: false })

const TILE = 1.05
const COVER: Record<string, string> = { '3': W.olive, '6': W.bark, '7': W.oliveDeep, '15': W.barkDeep }
const SKY = new THREE.Color(W.sky)

export type Viewport = 'wide' | 'narrow'
const FontC = createContext<string | undefined>(undefined)
function FontScope({ font, children }: { font?: string; children: React.ReactNode }) { return <FontC.Provider value={font}>{children}</FontC.Provider> }

// ---------------------------------------------------------------- nhấn (focus + context)
function stepSet(st: Step): Set<string> | null {
  if (st.focus === 'overview') return null // tất cả
  const sl = SLIDES.find((s) => s.id === st.focus)
  if (sl) return new Set([sl.id, ...(sl.target ? [sl.target] : []), ...(sl.target ? [] : ['notin-ring'])])
  return new Set([st.focus, ...SLIDES.filter((s) => s.target === st.focus).map((s) => s.id)])
}
const SETS = STEPS.map(stepSet)

/** Trọng số của từng bước tại tiến độ p (tam giác, tổng = 1). */
function weights(p: number) {
  return STEPS.map((_, i) => Math.max(0, 1 - Math.abs(p - i)))
}
function emphasis(id: string, w: number[]) {
  let e = 0
  for (let i = 0; i < w.length; i++) if (w[i]) e += w[i] * (SETS[i] === null || SETS[i]!.has(id) ? 1 : 0)
  return e
}
/** Chỉ tính các bước "đang soi" (không tính tổng quan): dùng cho viền chọn, nâng biển. */
function focusOf(id: string, w: number[]) {
  let e = 0
  for (let i = 0; i < w.length; i++) if (w[i] && SETS[i] && STEPS[i].focus === id) e += w[i]
  for (let i = 0; i < w.length; i++) {
    if (!w[i] || !SETS[i]) continue
    const sl = SLIDES.find((s) => s.id === STEPS[i].focus)
    if (sl && sl.target === id) e += w[i]
  }
  return Math.min(1, e)
}

type Reg = { id: string; kind: 'mat' | 'text' | 'line' | 'lift'; target: unknown; base: THREE.Color }
type Registry = { add: (r: Reg) => () => void; dirty: { v: boolean } }

function useReg(reg: Registry, id: string, kind: Reg['kind'], base: string) {
  // Ref dạng hàm: đăng ký đúng lúc vật thật sự gắn vào cảnh (kể cả chữ hiện muộn sau Suspense).
  const cleanup = useRef<(() => void) | undefined>(undefined)
  return useCallback((obj: unknown) => {
    cleanup.current?.()
    cleanup.current = obj ? reg.add({ id, kind, target: obj, base: new THREE.Color(base) }) : undefined
  }, [reg, id, kind, base])
}

// ---------------------------------------------------------------- vật thể
function Mat({ reg, id, color, rough = 0.9, flat = false }: { reg: Registry; id: string; color: string; rough?: number; flat?: boolean }) {
  const ref = useReg(reg, id, 'mat', color)
  return <meshStandardMaterial ref={ref as never} color={color} roughness={rough} flatShading={flat} />
}

function Txt({ reg, id, color, ...props }: { reg: Registry; id: string; color: string } & Omit<React.ComponentProps<typeof Text>, 'color' | 'id'>) {
  const ref = useReg(reg, id, 'text', color)
  const font = useContext(FontC)
  // Mỗi nhãn chờ font riêng: font chậm hay lỗi thì chỉ thiếu chữ, cảnh 3D vẫn hiện.
  return <Suspense fallback={null}><Text ref={ref as never} font={font} color={color} {...props} /></Suspense>
}

function Lot({ reg, id }: { reg: Registry; id: string }) {
  const s = SECTIONS.find((x) => x.id === id)!
  const ringRef = useReg(reg, id, 'line', W.clay)
  const ring = useMemo(() => roundedRect(TILE + 0.26, TILE + 0.46, 0.16, 0.03), [])
  return (
    <group>
      <RoundedBox args={[TILE, 0.08, TILE + 0.2]} radius={0.035} smoothness={3} position={[0, 0.08, 0.1]} receiveShadow castShadow>
        <Mat reg={reg} id={id} color={s.inList ? W.paper : W.mustardSoft} rough={0.95} />
      </RoundedBox>
      <group position={[0, 0.06, -0.08]} rotation={[0, 0.12, 0]} scale={0.82}>
        <RoundedBox args={[0.62, 0.13, 0.8]} radius={0.04} smoothness={3} position={[0, 0.065, 0]} castShadow receiveShadow>
          <Mat reg={reg} id={id} color={COVER[s.chapter]} rough={0.8} />
        </RoundedBox>
        <RoundedBox args={[0.58, 0.09, 0.74]} radius={0.02} smoothness={2} position={[0.03, 0.065, 0]} castShadow>
          <Mat reg={reg} id={id} color={W.paper} rough={0.95} />
        </RoundedBox>
        <RoundedBox args={[0.62, 0.025, 0.8]} radius={0.012} smoothness={2} position={[0, 0.142, 0]} castShadow>
          <Mat reg={reg} id={id} color={COVER[s.chapter]} rough={0.8} />
        </RoundedBox>
      </group>
      {!s.inList && (
        <group position={[0.4, 0.12, -0.38]}>
          <mesh position={[0, 0.3, 0]} castShadow><cylinderGeometry args={[0.012, 0.012, 0.6, 6]} /><Mat reg={reg} id={id} color={W.barkDeep} /></mesh>
          <mesh position={[0.11, 0.52, 0]} rotation={[0, 0, -Math.PI / 2]} castShadow><coneGeometry args={[0.08, 0.22, 3]} /><Mat reg={reg} id={id} color={W.mustard} flat /></mesh>
        </group>
      )}
      <Txt reg={reg} id={id} color={W.ink} position={[-0.44, 0.125, 0.6]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.13} anchorX="left" anchorY="bottom" fontWeight={700}>{id}</Txt>
      <Txt reg={reg} id={id} color={W.bark} position={[0.44, 0.125, 0.6]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.085} anchorX="right" anchorY="bottom">{'tr. ' + s.page}</Txt>
      <group position={[0, 0, 0.1]}><Line ref={ringRef as never} points={ring} color={W.clay} lineWidth={3.2} transparent opacity={0} /></group>
    </group>
  )
}

function SlideSign({ reg, sl }: { reg: Registry; sl: Slide }) {
  const face = sl.flag === 'notin' ? W.paper : sl.deck === 'Stacks' ? W.sage : W.oliveSoft
  const lift = useReg(reg, sl.id, 'lift', '#000')
  return (
    <group>
      <mesh position={[0, 0.12, 0]} castShadow><cylinderGeometry args={[0.025, 0.035, 0.24, 8]} /><Mat reg={reg} id={sl.id} color={W.bark} /></mesh>
      <group ref={lift as never} position={[0, 0.42, 0]} rotation={[-0.08, 0, 0]}>
        <RoundedBox args={[0.56, 0.38, 0.05]} radius={0.035} smoothness={3} castShadow receiveShadow>
          <Mat reg={reg} id={sl.id} color={face} rough={0.85} />
        </RoundedBox>
        <mesh position={[0, 0.115, 0.027]}><planeGeometry args={[0.4, 0.035]} /><Mat reg={reg} id={sl.id} color={W.bark} /></mesh>
        <mesh position={[-0.05, 0.05, 0.027]}><planeGeometry args={[0.3, 0.022]} /><Mat reg={reg} id={sl.id} color={W.oliveSoft} /></mesh>
        <Txt reg={reg} id={sl.id} color={W.ink} position={[0, -0.07, 0.03]} fontSize={0.1} fontWeight={700}>{(sl.deck === 'Stacks' ? 'Stacks ' : 'Lists ') + sl.n}</Txt>
        {sl.flag === 'conflict' && (
          <group position={[0.25, 0.17, 0.03]}>
            <mesh><sphereGeometry args={[0.075, 20, 14]} /><Mat reg={reg} id={sl.id} color={W.clay} rough={0.6} /></mesh>
            <Txt reg={reg} id={sl.id} color="#FFFFFF" position={[0, 0, 0.076]} fontSize={0.1} fontWeight={700}>!</Txt>
          </group>
        )}
      </group>
    </group>
  )
}

function roundedRect(w: number, d: number, r: number, y: number): [number, number, number][] {
  const out: [number, number, number][] = []
  const cs: [number, number, number][] = [[w / 2 - r, -d / 2 + r, -Math.PI / 2], [w / 2 - r, d / 2 - r, 0], [-w / 2 + r, d / 2 - r, Math.PI / 2], [-w / 2 + r, -d / 2 + r, Math.PI]]
  for (const [cx, cz, a0] of cs) for (let i = 0; i <= 6; i++) { const a = a0 + (i / 6) * (Math.PI / 2); out.push([cx + Math.cos(a) * r, y, cz + Math.sin(a) * r]) }
  out.push(out[0])
  return out
}

function Trees({ avoid }: { avoid: { x: number; z: number; w: number; d: number }[] }) {
  const pts = useMemo(() => {
    const r = rng(7), out: { p: [number, number, number]; s: number; c: string }[] = []
    let guard = 0
    while (out.length < 70 && guard++ < 4000) {
      const x = -20 + r() * 40, z = -16 + r() * 22
      if (avoid.some((a) => Math.abs(x - a.x) < a.w / 2 + 0.7 && Math.abs(z - a.z) < a.d / 2 + 0.7)) continue
      if (Math.abs(x) < 10 && z > 1.0 && z < 3.2) continue
      if (out.some((o) => Math.hypot(o.p[0] - x, o.p[2] - z) < 1.1)) continue
      const v = r()
      out.push({ p: [x, 0, z], s: 0.75 + r() * 0.6, c: v < 0.42 ? W.olive : v < 0.78 ? W.oliveDeep : v < 0.93 ? W.oliveSoft : W.mustard })
    }
    return out
  }, [avoid])
  const crown = useMemo(() => new THREE.IcosahedronGeometry(0.42, 0), [])
  const trunk = useMemo(() => new THREE.CylinderGeometry(0.05, 0.07, 0.5, 6), [])
  return (
    <group>
      <Instances geometry={trunk} castShadow receiveShadow limit={96}>
        <meshStandardMaterial color={W.bark} roughness={0.9} />
        {pts.map((t, i) => <Instance key={i} position={[t.p[0], 0.25 * t.s, t.p[2]]} scale={t.s} />)}
      </Instances>
      <Instances geometry={crown} castShadow receiveShadow limit={96}>
        <meshStandardMaterial roughness={0.85} flatShading />
        {pts.map((t, i) => <Instance key={i} position={[t.p[0], 0.78 * t.s, t.p[2]]} scale={t.s} color={t.c} rotation={[0, i, 0]} />)}
      </Instances>
    </group>
  )
}

// ---------------------------------------------------------------- camera theo tiến độ
const smooth = (t: number) => t * t * (3 - 2 * t)

function usePoses(vp: Viewport) {
  return useMemo(() => {
    const Wd = computeWorld()
    return STEPS.map((st) => {
      if (st.focus === 'overview') {
        const k = vp === 'narrow' ? 1.55 : 1.0
        return { t: new THREE.Vector3(1.0, 0, -2.6), o: new THREE.Vector3(-7.6, 10.4, 11.6).multiplyScalar(k), sx: 0, sy: vp === 'narrow' ? 0.12 : 0 }
      }
      const sl = SLIDES.find((s) => s.id === st.focus)
      const p = sl ? (sl.target ? Wd.secPos[sl.target] : Wd.slidePos[sl.id]) : Wd.secPos[st.focus]
      const t = new THREE.Vector3(p.x, 0.3, sl?.target ? p.z - 0.45 : p.z)
      const k = vp === 'narrow' ? 1.45 : 1
      return { t, o: new THREE.Vector3(-2.8, 3.9, 5.0).multiplyScalar(k), sx: vp === 'narrow' ? 0 : 0.17, sy: vp === 'narrow' ? 0.2 : 0 }
    })
  }, [vp])
}

function Director({ progress, vp, reduced, registry, dirty }: {
  progress: MutableRefObject<number>; vp: Viewport; reduced: boolean; registry: Reg[]; dirty: { v: boolean }
}) {
  const poses = usePoses(vp)
  const { camera, size, invalidate } = useThree()
  const cur = useRef<{ t: THREE.Vector3; p: THREE.Vector3; sx: number; sy: number; init: boolean }>({ t: new THREE.Vector3(), p: new THREE.Vector3(), sx: 0, sy: 0, init: false })
  const goal = useMemo(() => ({ t: new THREE.Vector3(), p: new THREE.Vector3(), sx: 0, sy: 0 }), [])
  const tmp = useMemo(() => new THREE.Color(), [])
  const shown = useRef(-1)

  useFrame((_, dt) => {
    const p = Math.min(Math.max(progress.current, 0), STEPS.length - 1)
    const i = Math.min(Math.floor(p), STEPS.length - 2), f = smooth(p - i)
    const a = poses[i], b = poses[i + 1]
    goal.t.lerpVectors(a.t, b.t, f)
    const off = new THREE.Vector3().lerpVectors(a.o, b.o, f)
    goal.p.copy(goal.t).add(off)
    goal.sx = a.sx + (b.sx - a.sx) * f
    goal.sy = a.sy + (b.sy - a.sy) * f

    const c = cur.current
    const k = reduced || !c.init ? 1 : 1 - Math.exp(-Math.min(dt, 0.05) * 6)
    if (!c.init) { c.t.copy(goal.t); c.p.copy(goal.p); c.sx = goal.sx; c.sy = goal.sy; c.init = true }
    c.t.lerp(goal.t, k); c.p.lerp(goal.p, k); c.sx += (goal.sx - c.sx) * k; c.sy += (goal.sy - c.sy) * k
    camera.position.copy(c.p)
    camera.lookAt(c.t)
    const cam = camera as THREE.PerspectiveCamera
    cam.setViewOffset(size.width, size.height, -c.sx * size.width, c.sy * size.height, size.width, size.height)

    // Độ nhấn: chỉ tính lại khi p đổi đáng kể
    if (dirty.v || Math.abs(shown.current - p) > 0.002) {
      shown.current = p; dirty.v = false
      const w = weights(p)
      for (const r of registry) {
        if (r.kind === 'line') {
          const m = (r.target as { material: THREE.Material & { opacity: number } }).material
          m.opacity = focusOf(r.id, w)
          continue
        }
        if (r.kind === 'lift') {
          (r.target as THREE.Object3D).position.y = 0.42 + 0.14 * focusOf(r.id, w)
          continue
        }
        const e = emphasis(r.id, w)
        tmp.copy(r.base).lerp(SKY, 0.6 * (1 - e))
        if (r.kind === 'mat') (r.target as THREE.MeshStandardMaterial).color.copy(tmp)
        else (r.target as { color: THREE.Color | string }).color = tmp.clone()
      }
    }
    if (c.p.distanceTo(goal.p) > 0.002 || c.t.distanceTo(goal.t) > 0.002 || Math.abs(c.sx - goal.sx) > 0.0005 || Math.abs(c.sy - goal.sy) > 0.0005) invalidate()
  })
  return null
}

// ---------------------------------------------------------------- cảnh
export function StoryWorld({ progress, vp, reduced, font, onReady }: {
  progress: MutableRefObject<number>; vp: Viewport; reduced: boolean; font?: string; onReady?: () => void
}) {
  const Wd = useMemo(computeWorld, [])
  const list = useMemo<Reg[]>(() => [], [])
  const dirty = useMemo(() => ({ v: true }), [])
  const { invalidate: inv } = useThree()
  const reg = useMemo<Registry>(() => ({
    dirty,
    add: (r) => { list.push(r); dirty.v = true; inv(); return () => { const i = list.indexOf(r); if (i >= 0) list.splice(i, 1) } },
  }), [list, dirty, inv])
  const avoid = useMemo(() => [...Wd.slabs.map((s) => ({ x: s.x, z: s.z - 0.9, w: s.w, d: 5.2 })), { x: 8.1, z: 0.1, w: 1.6, d: 1.6 }], [Wd])
  const { invalidate } = useThree()
  useEffect(() => { invalidate(); onReady?.() }, [invalidate, onReady])

  return (
    <>
      <color attach="background" args={[W.sky]} />
      <fog attach="fog" args={[W.sky, 24, 58]} />
      <hemisphereLight args={[W.light, '#CFC4A3', 1.15]} />
      <directionalLight color={W.light} position={[-7, 12, 8]} intensity={2.3} castShadow
        shadow-mapSize={[2048, 2048]} shadow-radius={6} shadow-blurSamples={12} shadow-normalBias={0.02} shadow-bias={-0.0004}
        shadow-camera-left={-18} shadow-camera-right={18} shadow-camera-top={14} shadow-camera-bottom={-14} shadow-camera-near={1} shadow-camera-far={44} />
      <mesh rotation={[-Math.PI / 2, 0, 0]} receiveShadow>
        <circleGeometry args={[70, 72]} />
        <meshStandardMaterial color={W.ground} roughness={1} />
      </mesh>
      {Wd.slabs.map((s) => (
        <group key={s.id} position={[s.x, 0, s.z]}>
          <RoundedBox args={[s.w, 0.06, 4.1]} radius={0.03} smoothness={3} position={[0, 0.03, -1.05]} receiveShadow>
            <meshStandardMaterial color={W.slab} roughness={1} />
          </RoundedBox>
          <Suspense fallback={null}><Text font={font} position={[-s.w / 2 + 0.2, 0.065, 0.92]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.17} color={W.bark} anchorX="left" anchorY="middle" fontWeight={700} maxWidth={s.w - 0.3}>
            {s.w < 2.5 ? s.title.split(' · ')[0] : s.title}
          </Text></Suspense>
        </group>
      ))}
      <FontScope font={font}>
        {SECTIONS.map((s) => (
          <group key={s.id} position={[Wd.secPos[s.id].x, 0.06, Wd.secPos[s.id].z]}><Lot reg={reg} id={s.id} /></group>
        ))}
        {SLIDES.map((sl) => (
          <group key={sl.id} position={[Wd.slidePos[sl.id].x, 0.06, Wd.slidePos[sl.id].z]}><SlideSign reg={reg} sl={sl} /></group>
        ))}
      </FontScope>
      <group position={[8.1, 0, 0.1]}>
        <Line points={roundedRect(1.3, 1.3, 0.16, 0.02)} color={W.slate} lineWidth={2.2} dashed dashSize={0.12} gapSize={0.08} />
        <Suspense fallback={null}><Text font={font} position={[0, 0.02, 0.85]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.13} color={W.slate} fontWeight={700}>Không có trong sách</Text></Suspense>
      </group>
      <Trees avoid={avoid} />
      <Director progress={progress} vp={vp} reduced={reduced} registry={list} dirty={dirty} />
    </>
  )
}

