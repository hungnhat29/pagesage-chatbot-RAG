import { useEffect, useMemo, useRef } from 'react'
import { useFrame, useThree, type ThreeElements } from '@react-three/fiber'
import {
  DataTexture, NoColorSpace, RepeatWrapping, RGBAFormat, LinearFilter, LinearMipmapLinearFilter,
  Shape, ExtrudeGeometry, type Group, Vector2,
} from 'three'
import { C, FRAME_MS } from './tokens'

// --- Số ngẫu nhiên tất định: cùng dữ liệu → cùng hình (ảnh chụp test ổn định) ---
export function rng(seed: number) {
  let s = seed >>> 0
  return () => {
    s = (s + 0x6d2b79f5) >>> 0
    let t = s
    t = Math.imul(t ^ (t >>> 15), t | 1)
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61)
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

// --- Normal map vân giấy, sinh tại chỗ (không tải tài nguyên ngoài). Dữ liệu → NoColorSpace (r3f-textures). ---
let paperNormal: DataTexture | null = null
export function usePaperNormal() {
  return useMemo(() => {
    if (paperNormal) return paperNormal
    const N = 256
    const r = rng(7)
    const h = new Float32Array(N * N)
    // nhiễu sợi giấy: vài lớp nhiễu giá trị, kéo dài theo một hướng
    for (let oct = 0; oct < 3; oct++) {
      const cells = 8 << oct
      const grid = Array.from({ length: (cells + 1) * (cells + 1) }, () => r())
      for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
        const gx = (x / N) * cells, gy = (y / N) * cells * 0.6
        const ix = Math.floor(gx), iy = Math.floor(gy) % cells
        const fx = gx - ix, fy = gy - Math.floor(gy)
        const a = grid[iy * (cells + 1) + ix], b = grid[iy * (cells + 1) + ix + 1]
        const c = grid[(iy + 1) * (cells + 1) + ix], d = grid[(iy + 1) * (cells + 1) + ix + 1]
        const sx = fx * fx * (3 - 2 * fx), sy = fy * fy * (3 - 2 * fy)
        h[y * N + x] += ((a * (1 - sx) + b * sx) * (1 - sy) + (c * (1 - sx) + d * sx) * sy) / (1 << oct)
      }
    }
    for (let i = 0; i < h.length; i++) h[i] += (r() - 0.5) * 0.15 // hạt mịn
    const data = new Uint8Array(N * N * 4)
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
      const l = h[y * N + ((x - 1 + N) % N)], rr = h[y * N + ((x + 1) % N)]
      const u = h[((y - 1 + N) % N) * N + x], d = h[((y + 1) % N) * N + x]
      const nx = (l - rr) * 2.0, ny = (u - d) * 2.0, nz = 1
      const len = Math.hypot(nx, ny, nz)
      const i = (y * N + x) * 4
      data[i] = ((nx / len) * 0.5 + 0.5) * 255
      data[i + 1] = ((ny / len) * 0.5 + 0.5) * 255
      data[i + 2] = ((nz / len) * 0.5 + 0.5) * 255
      data[i + 3] = 255
    }
    const tex = new DataTexture(data, N, N, RGBAFormat)
    tex.colorSpace = NoColorSpace
    tex.wrapS = tex.wrapT = RepeatWrapping
    tex.magFilter = LinearFilter
    tex.minFilter = LinearMipmapLinearFilter
    tex.generateMipmaps = true
    tex.needsUpdate = true
    paperNormal = tex
    return tex
  }, [])
}

// --- Vật liệu giấy: nhám, không kim loại (DESIGN.md › 3D › Vật liệu giấy) ---
export function PaperMaterial({ color, repeat = 2, attach }: { color: string; repeat?: number; attach?: string }) {
  const normal = usePaperNormal()
  const map = useMemo(() => { const t = normal.clone(); t.repeat.set(repeat, repeat); t.needsUpdate = true; return t }, [normal, repeat])
  useEffect(() => () => map.dispose(), [map])
  return <meshStandardMaterial attach={attach} color={color} roughness={0.95} metalness={0} normalMap={map} normalScale={new Vector2(0.25, 0.25)} />
}

// --- Tấm giấy cắt có độ dày: mặt màu + mép kraft (material array theo group của ExtrudeGeometry) ---
export function useCutout(points: [number, number][], depth = 0.02) {
  const geo = useMemo(() => {
    const s = new Shape()
    points.forEach(([x, y], i) => (i ? s.lineTo(x, y) : s.moveTo(x, y)))
    s.closePath()
    const g = new ExtrudeGeometry(s, { depth, bevelEnabled: false, curveSegments: 4 })
    g.computeVertexNormals()
    return g
  }, [points, depth])
  useEffect(() => () => geo.dispose(), [geo])
  return geo
}

export function Cutout({ points, color, edge = C.paperKraft, depth = 0.02, ...props }: {
  points: [number, number][]; color: string; edge?: string; depth?: number
} & ThreeElements['group']) {
  const geo = useCutout(points, depth)
  return (
    <group {...props}>
      <mesh geometry={geo} castShadow receiveShadow>
        <PaperMaterial attach="material-0" color={color} />
        <meshStandardMaterial attach="material-1" color={edge} roughness={1} metalness={0} />
      </mesh>
    </group>
  )
}

// --- Đường viền răng cưa / đồi núi tất định ---
export function ridge(width: number, base: number, peak: number, seed: number, steps = 24, jag = 0.12): [number, number][] {
  const r = rng(seed)
  const pts: [number, number][] = [[-width / 2, 0]]
  for (let i = 0; i <= steps; i++) {
    const t = i / steps
    const x = -width / 2 + t * width
    const hill = Math.sin(t * Math.PI) * peak + Math.sin(t * Math.PI * 3 + seed) * peak * 0.18
    pts.push([x, base + hill + (r() - 0.5) * jag])
  }
  pts.push([width / 2, 0])
  return pts
}

export function deckledRect(w: number, h: number, seed: number, jag = 0.025): [number, number][] {
  const r = rng(seed)
  const pts: [number, number][] = []
  const n = 18
  for (let i = 0; i <= n; i++) pts.push([-w / 2 + (w * i) / n, h / 2 + (r() - 0.5) * jag])
  for (let i = 1; i <= n; i++) pts.push([w / 2 + (r() - 0.5) * jag * 0.6, h / 2 - (h * i) / n])
  for (let i = 1; i <= n; i++) pts.push([w / 2 - (w * i) / n, -h / 2 + (r() - 0.5) * jag])
  for (let i = 1; i < n; i++) pts.push([-w / 2 + (r() - 0.5) * jag * 0.6, -h / 2 + (h * i) / n])
  return pts
}

// --- Đồng hồ stop motion: số khung 12 fps, chỉ đánh thức render khi cần (frameloop="demand") ---
export function useStopMotionClock(active: boolean) {
  const invalidate = useThree((s) => s.invalidate)
  const frame = useRef(0)
  useEffect(() => {
    if (!active) { invalidate(); return }
    const id = window.setInterval(() => { frame.current++; invalidate() }, FRAME_MS)
    return () => window.clearInterval(id)
  }, [active, invalidate])
  return frame
}

// "Boil": rung khung theo 3 trạng thái cố định, đổi mỗi 3 khung (motion.boil).
const BOIL = [[0, 0, 0], [0.004, -0.004, 0.004], [-0.004, 0.003, -0.003]] as const
export function Boil({ frame, seed, amp = 1, children }: { frame: React.MutableRefObject<number>; seed: number; amp?: number; children: React.ReactNode }) {
  const g = useRef<Group>(null)
  useFrame(() => {
    if (!g.current) return
    const k = BOIL[(Math.floor(frame.current / 3) + seed) % 3]
    g.current.rotation.z = k[0] * amp
    g.current.position.x = k[1] * amp * 4
    g.current.position.y = k[2] * amp * 4
  })
  return <group ref={g}>{children}</group>
}

// Ánh sáng bàn học: đèn ấm từ trên-trái (khớp hướng bóng CSS) + hemisphere (DESIGN.md › Ánh sáng).
export function DeskLights({ extent = 6 }: { extent?: number }) {
  return (
    <>
      <hemisphereLight args={[C.paperBase, C.bark500, 0.6]} />
      <directionalLight
        color={C.light}
        position={[-4, 6, 6]}
        intensity={2.2}
        castShadow
        shadow-mapSize={[1024, 1024]}
        shadow-camera-left={-extent}
        shadow-camera-right={extent}
        shadow-camera-top={extent}
        shadow-camera-bottom={-extent}
        shadow-camera-near={0.5}
        shadow-camera-far={30}
        shadow-normalBias={0.03}
      />
    </>
  )
}

// Đánh dấu canvas sẵn sàng sau khung hình đầu tiên (cho test Playwright: [data-ready="true"]).
export function ReadySignal({ canvas }: { canvas: HTMLCanvasElement }) {
  const done = useRef(false)
  useFrame(() => {
    if (done.current) return
    done.current = true
    requestAnimationFrame(() => canvas.setAttribute('data-ready', 'true'))
  })
  return null
}

// Nhãn chữ 3D: troika cần font tự host có glyph tiếng Việt (DESIGN.md › Typography) — truyền qua context.
import { createContext, useContext } from 'react'
import { Text } from '@react-three/drei'
export const FontCtx = createContext<string | undefined>(undefined)
export function Label(props: React.ComponentProps<typeof Text>) {
  const font = useContext(FontCtx)
  return <Text font={font} {...props} />
}
