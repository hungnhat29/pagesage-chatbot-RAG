// Gắn cảnh R3F vào mọi <canvas data-r3f-scene="hero|map"> trong trang. Không tạo biến toàn cục.
// Thuộc tính đọc từ canvas: data-font (URL font .ttf có tiếng Việt), data-preset, data-filter, data-selected.
// Cảnh báo về lựa chọn qua sự kiện 'r3f-select' (detail: {kind, id} | null) phát trên chính canvas.
import { Suspense } from 'react'
import { createRoot, events, extend, type ReconcilerRoot } from '@react-three/fiber'
import * as THREE from 'three'
import { WorldScene, type Filter, type Preset } from './World'
import { FontCtx } from './paper'

// R3F 9: đăng ký toàn bộ lớp Three cho root tự tạo (Canvas của R3F làm việc này sẵn).
// eslint-disable-next-line @typescript-eslint/no-explicit-any
extend(THREE as any)

type Entry = { root: ReconcilerRoot<HTMLCanvasElement>; ro: ResizeObserver; mo: MutationObserver }
const roots = new Map<HTMLCanvasElement, Entry>()
const reducedQuery = typeof matchMedia === 'function' ? matchMedia('(prefers-reduced-motion: reduce)') : null

function size(c: HTMLCanvasElement) {
  const r = c.getBoundingClientRect()
  return { width: Math.max(1, r.width || c.clientWidth), height: Math.max(1, r.height || c.clientHeight), top: 0, left: 0 }
}

function render(c: HTMLCanvasElement, e: Entry) {
  const kind = c.dataset.r3fScene
  const reduced = !!reducedQuery?.matches
  const font = c.dataset.font || undefined
  const scene = <WorldScene canvas={c} reduced={reduced} mode={kind === 'map' ? 'map' : 'hero'}
    preset={(c.dataset.preset as Preset) || 'tilt'}
    filter={(c.dataset.filter as Filter) || 'all'}
    selected={c.dataset.selected || null}
    focus={c.dataset.focus || null}
    shift={Number(c.dataset.shift || 0)} />
  e.root.render(<FontCtx.Provider value={font}><Suspense fallback={null}>{scene}</Suspense></FontCtx.Provider>)
}

async function mount(c: HTMLCanvasElement) {
  if (roots.has(c)) return
  let gl: WebGLRenderingContext | null = null
  try { gl = (c.getContext('webgl2') || c.getContext('webgl')) as WebGLRenderingContext | null } catch { gl = null }
  if (!gl) { c.setAttribute('data-webgl', 'unavailable'); return } // để lộ ảnh tĩnh phía sau (dự phòng 2D)
  const root = createRoot(c)
  await root.configure({
    events,
    frameloop: 'demand',
    dpr: [1, 2],
    shadows: 'percentage',
    size: size(c),
    gl: { antialias: true, alpha: false },
    camera: { fov: 30, near: 0.1, far: 120, position: [-6, 9, 9] },
  })
  const ro = new ResizeObserver(() => { void root.configure({ size: size(c) }).then(() => { const en = roots.get(c); if (en) render(c, en) }) })
  ro.observe(c)
  const mo = new MutationObserver(() => render(c, entry))
  mo.observe(c, { attributes: true, attributeFilter: ['data-preset', 'data-filter', 'data-selected', 'data-font', 'data-focus', 'data-shift'] })
  const entry: Entry = { root, ro, mo }
  roots.set(c, entry)
  render(c, entry)
}

function unmount(c: HTMLCanvasElement) {
  const e = roots.get(c)
  if (!e) return
  e.ro.disconnect(); e.mo.disconnect(); e.root.unmount()
  roots.delete(c)
}

function scan() {
  document.querySelectorAll<HTMLCanvasElement>('canvas[data-r3f-scene]').forEach((c) => { void mount(c) })
  for (const c of [...roots.keys()]) if (!c.isConnected) unmount(c)
}

const boot = () => {
  scan()
  new MutationObserver(scan).observe(document.documentElement, { childList: true, subtree: true })
  reducedQuery?.addEventListener?.('change', () => roots.forEach((e, c) => render(c, e)))
}
if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot)
else boot()
