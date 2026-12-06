// "Thị trấn giáo trình": một thế giới low-poly mềm, bo tròn, dùng chung cho hero (kể chuyện theo bước)
// và bản đồ đối chiếu (xoay, lọc, chọn). Theo r3f-skills: frameloop demand + invalidate khi camera còn di chuyển,
// vật liệu matte, bóng 'percentage' + radius, Instances cho cây, điều khiển DOM nằm ngoài canvas.
import { useEffect, useMemo, useRef, useState } from 'react'
import { useFrame, useThree } from '@react-three/fiber'
import { Instance, Instances, Line, OrbitControls, RoundedBox } from '@react-three/drei'
import * as THREE from 'three'
import { CHAPTERS, SECTIONS, SLIDES, type Slide } from './mapData'
import { Label, ReadySignal, rng } from './paper'

// Bảng màu: 4 màu gốc + màu phối thêm (DESIGN.md v2).
export const W = {
  bark: '#654D3E', olive: '#8D9059', sage: '#C5C598', cream: '#F5EECD',
  ink: '#231B16', barkDeep: '#4C3A2E', oliveDeep: '#5C5F33', oliveSoft: '#AFB18B',
  paper: '#FFFDF6', sky: '#EEF0E4', ground: '#D9DBBC', slab: '#F5EECD',
  clay: '#C8643C', clayDeep: '#B5532F', mustard: '#D9A54A', mustardSoft: '#F3E3BA', slate: '#5E7A8A',
  light: '#FFF1D6',
}

export type Filter = 'all' | 'out' | 'notin' | 'conflict'
export type Preset = 'front' | 'tilt' | 'top'
export type Sel = { kind: 'slide' | 'section'; id: string } | null

const TILE = 1.05, STEP = 1.35, SLAB_PAD = 0.25, CH_GAP = 1.2
const COVER: Record<string, string> = { '3': W.olive, '6': W.bark, '7': W.oliveDeep, '15': W.barkDeep }

type Pos = { x: number; z: number }
export function computeWorld() {
  return (() => {
    const secPos: Record<string, Pos> = {}
    const slabs: { id: string; title: string; x: number; z: number; w: number }[] = []
    const rows: string[][] = [['3', '6'], ['7', '15']]
    const rowZ = [0, -5.8]
    rows.forEach((ids, r) => {
      const widths = ids.map((id) => SECTIONS.filter((s) => s.chapter === id).length * STEP + SLAB_PAD * 2 - (STEP - TILE))
      const total = widths.reduce((a, b) => a + b, 0) + CH_GAP * (ids.length - 1)
      let x = -total / 2
      ids.forEach((id, i) => {
        const w = widths[i]
        const secs = SECTIONS.filter((s) => s.chapter === id)
        secs.forEach((s, k) => { secPos[s.id] = { x: x + SLAB_PAD + TILE / 2 + k * STEP, z: rowZ[r] } })
        slabs.push({ id, title: CHAPTERS.find((c) => c.id === id)!.title, x: x + w / 2, z: rowZ[r], w })
        x += w + CH_GAP
      })
    })
    const slidePos: Record<string, Pos & { k: number }> = {}
    const count: Record<string, number> = {}
    for (const sl of SLIDES) {
      if (!sl.target) { slidePos[sl.id] = { x: 8.1, z: 0.1, k: 0 }; continue }
      const k = count[sl.target] = (count[sl.target] ?? -1) + 1
      const p = secPos[sl.target]
      slidePos[sl.id] = { x: p.x, z: p.z - 0.82 - k * 0.5, k }
    }
    return { secPos, slabs, slidePos, rowZ }
  })()
}
function useWorld() { return useMemo(computeWorld, []) }

function matches(sl: Slide, f: Filter) {
  return f === 'all' || sl.flag === f
}

const tmp = new THREE.Color()
function dim(hex: string, on: boolean) {
  return on ? hex : '#' + tmp.set(hex).lerp(new THREE.Color(W.sky), 0.55).getHexString()
}

// ---------------------------------------------------------------- mảnh ghép
function Trees({ avoid }: { avoid: { x: number; z: number; w: number; d: number }[] }) {
  const pts = useMemo(() => {
    const r = rng(7), out: { p: [number, number, number]; s: number; c: string }[] = []
    let guard = 0
    while (out.length < 46 && guard++ < 2000) {
      const x = -15 + r() * 30, z = -12 + r() * 15
      if (avoid.some((a) => Math.abs(x - a.x) < a.w / 2 + 0.7 && Math.abs(z - a.z) < a.d / 2 + 0.7)) continue
      if (Math.abs(x) < 10 && z > 1.0) continue
      if (out.some((o) => Math.hypot(o.p[0] - x, o.p[2] - z) < 1.1)) continue
      out.push({ p: [x, 0, z], s: 0.75 + r() * 0.6, c: (() => { const v = r(); return v < 0.42 ? W.olive : v < 0.78 ? W.oliveDeep : v < 0.93 ? W.oliveSoft : W.mustard })() })
    }
    return out
  }, [avoid])
  const crown = useMemo(() => new THREE.IcosahedronGeometry(0.42, 0), [])
  const trunk = useMemo(() => new THREE.CylinderGeometry(0.05, 0.07, 0.5, 6), [])
  return (
    <group>
      <Instances geometry={trunk} castShadow receiveShadow limit={64}>
        <meshStandardMaterial color={W.bark} roughness={0.9} />
        {pts.map((t, i) => <Instance key={i} position={[t.p[0], 0.25 * t.s, t.p[2]]} scale={t.s} />)}
      </Instances>
      <Instances geometry={crown} castShadow receiveShadow limit={64}>
        <meshStandardMaterial roughness={0.85} flatShading />
        {pts.map((t, i) => <Instance key={i} position={[t.p[0], 0.78 * t.s, t.p[2]]} scale={t.s} color={t.c} rotation={[0, i, 0]} />)}
      </Instances>
    </group>
  )
}

function Book({ cover, on }: { cover: string; on: boolean }) {
  return (
    <group position={[0, 0.06, -0.08]} rotation={[0, 0.12, 0]} scale={0.82}>
      <RoundedBox args={[0.62, 0.13, 0.8]} radius={0.04} smoothness={3} position={[0, 0.065, 0]} castShadow receiveShadow>
        <meshStandardMaterial color={dim(cover, on)} roughness={0.8} />
      </RoundedBox>
      <RoundedBox args={[0.58, 0.09, 0.74]} radius={0.02} smoothness={2} position={[0.03, 0.065, 0]} castShadow>
        <meshStandardMaterial color={dim(W.paper, on)} roughness={0.95} />
      </RoundedBox>
      <RoundedBox args={[0.62, 0.025, 0.8]} radius={0.012} smoothness={2} position={[0, 0.142, 0]} castShadow>
        <meshStandardMaterial color={dim(cover, on)} roughness={0.8} />
      </RoundedBox>
    </group>
  )
}

function Outline({ w, d, color, width = 3, dashed = false, y = 0.13 }: { w: number; d: number; color: string; width?: number; dashed?: boolean; y?: number }) {
  const pts = useMemo(() => {
    const r = 0.14, out: [number, number, number][] = []
    const corners: [number, number, number][] = [[w / 2 - r, -d / 2 + r, -Math.PI / 2], [w / 2 - r, d / 2 - r, 0], [-w / 2 + r, d / 2 - r, Math.PI / 2], [-w / 2 + r, -d / 2 + r, Math.PI]]
    for (const [cx, cz, a0] of corners) for (let i = 0; i <= 6; i++) { const a = a0 + (i / 6) * (Math.PI / 2); out.push([cx + Math.cos(a) * r, y, cz + Math.sin(a) * r]) }
    out.push(out[0])
    return out
  }, [w, d, y])
  return <Line points={pts} color={color} lineWidth={width} dashed={dashed} dashSize={0.12} gapSize={0.08} />
}

function Pennant({ color, position }: { color: string; position: [number, number, number] }) {
  return (
    <group position={position}>
      <mesh position={[0, 0.3, 0]} castShadow><cylinderGeometry args={[0.012, 0.012, 0.6, 6]} /><meshStandardMaterial color={W.barkDeep} /></mesh>
      <mesh position={[0.11, 0.52, 0]} rotation={[0, 0, -Math.PI / 2]} castShadow><coneGeometry args={[0.08, 0.22, 3]} /><meshStandardMaterial color={color} roughness={0.7} flatShading /></mesh>
    </group>
  )
}

function SectionLot({ id, on, selected, onSelect }: { id: string; on: boolean; selected: boolean; onSelect: () => void }) {
  const s = SECTIONS.find((x) => x.id === id)!
  const tile = s.inList ? W.paper : W.mustardSoft
  return (
    <group onClick={(e) => { e.stopPropagation(); onSelect() }}>
      <RoundedBox args={[TILE, 0.08, TILE + 0.2]} radius={0.035} smoothness={3} position={[0, 0.08, 0.1]} receiveShadow castShadow>
        <meshStandardMaterial color={dim(tile, on)} roughness={0.95} />
      </RoundedBox>
      <Book cover={COVER[s.chapter]} on={on} />
      {!s.inList && <Pennant color={dim(W.mustard, on)} position={[0.4, 0.12, -0.38]} />}
      <Label position={[-0.44, 0.125, 0.6]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.13} color={dim(W.ink, on)} anchorX="left" anchorY="bottom" fontWeight={700}>{id}</Label>
      <Label position={[0.44, 0.125, 0.6]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.085} color={dim(W.bark, on)} anchorX="right" anchorY="bottom">{'tr. ' + s.page}</Label>
      {selected && <group position={[0, 0, 0.1]}><Outline w={TILE + 0.24} d={TILE + 0.44} color={W.clay} width={3.2} y={0.03} /></group>}
    </group>
  )
}

function SlideCard({ sl, on, selected, onSelect }: { sl: Slide; on: boolean; selected: boolean; onSelect: () => void }) {
  const face = sl.flag === 'notin' ? W.paper : sl.deck === 'Stacks' ? W.sage : W.oliveSoft
  const lift = selected ? 0.12 : 0
  return (
    <group onClick={(e) => { e.stopPropagation(); onSelect() }}>
      <mesh position={[0, 0.12, 0]} castShadow><cylinderGeometry args={[0.025, 0.035, 0.24, 8]} /><meshStandardMaterial color={dim(W.bark, on)} /></mesh>
      <group position={[0, 0.42 + lift, 0]} rotation={[-0.08, 0, 0]}>
        <RoundedBox args={[0.56, 0.38, 0.05]} radius={0.035} smoothness={3} castShadow receiveShadow>
          <meshStandardMaterial color={dim(face, on)} roughness={0.85} />
        </RoundedBox>
        <mesh position={[0, 0.115, 0.027]}><planeGeometry args={[0.4, 0.035]} /><meshStandardMaterial color={dim(W.ink, on)} transparent opacity={0.55} /></mesh>
        <mesh position={[-0.05, 0.05, 0.027]}><planeGeometry args={[0.3, 0.022]} /><meshStandardMaterial color={dim(W.ink, on)} transparent opacity={0.3} /></mesh>
        <Label position={[0, -0.07, 0.03]} fontSize={0.1} color={dim(W.ink, on)} fontWeight={700}>{(sl.deck === 'Stacks' ? 'Stacks ' : 'Lists ') + sl.n}</Label>
        {sl.flag === 'conflict' && (
          <group position={[0.25, 0.17, 0.03]}>
            <mesh><sphereGeometry args={[0.075, 16, 12]} /><meshStandardMaterial color={dim(W.clay, on)} roughness={0.6} /></mesh>
            <Label position={[0, 0, 0.076]} fontSize={0.1} color="#FFFFFF" fontWeight={700}>!</Label>
          </group>
        )}
        {selected && <Line points={[[-0.31, -0.22, 0.03], [0.31, -0.22, 0.03], [0.31, 0.22, 0.03], [-0.31, 0.22, 0.03], [-0.31, -0.22, 0.03]]} color={W.clay} lineWidth={3} />}
      </group>
    </group>
  )
}

// ---------------------------------------------------------------- camera
const OFFSETS: Record<Preset, [number, number, number]> = { front: [0, 7.4, 13.6], tilt: [-7.6, 10.4, 11.6], top: [0, 19, 2.6] }

function CameraRig({ goalTarget, goalOffset, shift, reduced, controlled }: {
  goalTarget: THREE.Vector3; goalOffset: THREE.Vector3; shift: number; reduced: boolean; controlled: boolean
}) {
  const { camera, invalidate, controls } = useThree() as unknown as { camera: THREE.PerspectiveCamera; invalidate: () => void; controls: { target: THREE.Vector3; update: () => void } | null }
  const target = useRef(goalTarget.clone())
  const first = useRef(true)
  const moving = useRef(true)
  const goalPos = useMemo(() => {
    const t = goalTarget.clone()
    if (shift) { // dời khung hình để vật nằm lệch phải (thẻ chữ chiếm bên trái)
      const fwd = goalOffset.clone().multiplyScalar(-1).normalize()
      const right = new THREE.Vector3().crossVectors(fwd, new THREE.Vector3(0, 1, 0)).normalize()
      t.addScaledVector(right, -shift)
    }
    return { t, p: t.clone().add(goalOffset) }
  }, [goalTarget, goalOffset, shift])
  useEffect(() => { moving.current = true; invalidate() }, [goalPos, invalidate])
  useFrame((_, dt) => {
    if (!moving.current) return
    const k = reduced || first.current ? 1 : 1 - Math.exp(-Math.min(dt, 0.05) * 3.2)
    first.current = false
    camera.position.lerp(goalPos.p, k)
    target.current.lerp(goalPos.t, k)
    if (controlled && controls) { controls.target.copy(target.current); controls.update() } else camera.lookAt(target.current)
    if (camera.position.distanceTo(goalPos.p) < 0.004 && target.current.distanceTo(goalPos.t) < 0.004) moving.current = false
    else invalidate()
  })
  return null
}

// ---------------------------------------------------------------- cảnh
export function WorldScene({ canvas, mode, preset, filter, selected, focus, shift, reduced }: {
  canvas: HTMLCanvasElement; mode: 'hero' | 'map'; preset: Preset; filter: Filter; selected: string | null
  focus: string | null; shift: number; reduced: boolean
}) {
  const Wd = useWorld()
  const [sel, setSel] = useState<Sel>(null)
  const pick = mode === 'hero' ? focus : selected
  useEffect(() => {
    if (!pick || pick === 'overview') { setSel(null); return }
    setSel(SECTIONS.some((s) => s.id === pick) ? { kind: 'section', id: pick } : { kind: 'slide', id: pick })
  }, [pick])
  const choose = (next: Sel) => {
    if (mode !== 'map') return
    setSel(next)
    canvas.dispatchEvent(new CustomEvent('r3f-select', { bubbles: true, detail: next }))
  }

  const slideOn = (sl: Slide) => {
    if (!matches(sl, filter)) return false
    if (!sel) return true
    return sel.kind === 'slide' ? sel.id === sl.id : sl.target === sel.id
  }
  const secOn = (id: string) => {
    if (filter !== 'all' && !SLIDES.some((s) => s.target === id && matches(s, filter))) return false
    if (!sel) return true
    return sel.kind === 'section' ? sel.id === id : SLIDES.find((s) => s.id === sel.id)?.target === id
  }
  const selSecId = sel?.kind === 'section' ? sel.id : sel ? SLIDES.find((s) => s.id === sel.id)?.target ?? null : null

  // Đích camera
  const { goalTarget, goalOffset } = useMemo(() => {
    const center = new THREE.Vector3(1.0, 0, -2.4)
    let t = center, off = new THREE.Vector3(...OFFSETS[preset])
    if (sel) {
      const p = sel.kind === 'section' ? Wd.secPos[sel.id] : Wd.slidePos[sel.id]
      t = new THREE.Vector3(p.x, 0.25, sel.kind === 'section' ? p.z - 0.5 : p.z + 0.3)
      off = mode === 'hero' ? new THREE.Vector3(-2.8, 3.9, 5.0) : off.clone().multiplyScalar(0.42)
    } else if (mode === 'hero') {
      off = new THREE.Vector3(-6.2, 9.2, 11.5)
    }
    return { goalTarget: t, goalOffset: off }
  }, [sel, preset, mode, Wd])

  const avoid = useMemo(() => [
    ...Wd.slabs.map((s) => ({ x: s.x, z: s.z - 0.9, w: s.w, d: 5.2 })),
    { x: 8.1, z: 0.1, w: 1.6, d: 1.6 },
  ], [Wd])

  return (
    <>
      <color attach="background" args={[W.sky]} />
      <fog attach="fog" args={[W.sky, 22, 46]} />
      <hemisphereLight args={[W.light, '#CFC4A3', 1.15]} />
      <directionalLight color={W.light} position={[-7, 12, 8]} intensity={2.3} castShadow
        shadow-mapSize={[2048, 2048]} shadow-radius={6} shadow-blurSamples={12} shadow-normalBias={0.02} shadow-bias={-0.0004}
        shadow-camera-left={-16} shadow-camera-right={16} shadow-camera-top={12} shadow-camera-bottom={-12} shadow-camera-near={1} shadow-camera-far={40} />

      <mesh rotation={[-Math.PI / 2, 0, 0]} receiveShadow onClick={() => choose(null)}>
        <circleGeometry args={[48, 64]} />
        <meshStandardMaterial color={W.ground} roughness={1} />
      </mesh>

      {Wd.slabs.map((s) => (
        <group key={s.id} position={[s.x, 0, s.z]}>
          <RoundedBox args={[s.w, 0.06, 4.1]} radius={0.03} smoothness={3} position={[0, 0.03, -1.05]} receiveShadow>
            <meshStandardMaterial color={W.slab} roughness={1} />
          </RoundedBox>
          <Label position={[-s.w / 2 + 0.2, 0.065, 0.92]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.17} color={W.bark} anchorX="left" anchorY="middle" fontWeight={700} maxWidth={s.w - 0.3}>
            {s.w < 2.5 ? s.title.split(' · ')[0] : s.title}
          </Label>
        </group>
      ))}

      {SECTIONS.map((s) => (
        <group key={s.id} position={[Wd.secPos[s.id].x, 0.06, Wd.secPos[s.id].z]}>
          <SectionLot id={s.id} on={secOn(s.id)} selected={selSecId === s.id}
            onSelect={() => choose(sel?.kind === 'section' && sel.id === s.id ? null : { kind: 'section', id: s.id })} />
        </group>
      ))}

      {SLIDES.map((sl) => (
        <group key={sl.id} position={[Wd.slidePos[sl.id].x, 0.06, Wd.slidePos[sl.id].z]}>
          <SlideCard sl={sl} on={slideOn(sl)} selected={sel?.kind === 'slide' && sel.id === sl.id}
            onSelect={() => choose(sel?.kind === 'slide' && sel.id === sl.id ? null : { kind: 'slide', id: sl.id })} />
        </group>
      ))}

      {/* Slide không có trong sách: đứng một mình ngoài thị trấn, vòng nét đứt màu slate */}
      <group position={[8.1, 0.0, 0.1]}>
        <Outline w={1.3} d={1.3} color={W.slate} width={2.2} dashed y={0.02} />
        <Label position={[0, 0.02, 0.85]} rotation={[-Math.PI / 2, 0, 0]} fontSize={0.13} color={W.slate} fontWeight={700}>Không có trong sách</Label>
      </group>

      <Trees avoid={avoid} />
      <CameraRig goalTarget={goalTarget} goalOffset={goalOffset} shift={shift} reduced={reduced} controlled={mode === 'map'} />
      {mode === 'map' && (
        <OrbitControls makeDefault enablePan={false} minDistance={3.5} maxDistance={26}
          minPolarAngle={0.15} maxPolarAngle={1.35} minAzimuthAngle={-0.9} maxAzimuthAngle={0.9} enableDamping={false} />
      )}
      <ReadySignal canvas={canvas} />
    </>
  )
}
