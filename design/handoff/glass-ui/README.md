# Hướng dẫn: giao diện kính (liquid glass) + nền 3D cầu mờ cho mọi trang trừ trang giới thiệu

- Bản chạy thật (mở toàn màn hình, thử 2 công tắc trên thanh điều hướng, thêm `?p=table` để xem trang bảng):
  https://claude.ai/artifact/LHDpULKvYhPSWh8UK2hRKf
- Thiết kế từng màn: canvas "Giấy Ôn Tập – Giao diện" (9 artboard trừ Landing đã đổi sang kiểu mới).
- Lý do và nguồn: `docs/research/Liquid glass và nền 3D cho UI.md`.
- Xem offline: mở `preview/index.html`.

## 0. Sửa luật dự án trước (bắt buộc, nếu không Claude Code sẽ làm bản phẳng)

`CLAUDE.md`, mục Luật cứng — thay câu "Trang dữ liệu không dùng canvas 3D." bằng:

> Trang dữ liệu không dùng canvas 3D để **trình bày dữ liệu**. Được phép dùng **một** canvas nền trang trí
> (`AmbientBackground`, `aria-hidden`, không nhận chuột, có nút tắt, đứng yên khi reduced-motion)
> theo `design/handoff/glass-ui/README.md`. Bảng, khung đọc, hội thoại luôn nằm trên lớp `surface-solid`.

`DESIGN.md`: thêm mục "Kính và nền 3D (v2.1)" — copy bảng ở mục 2 và token trong `src/glass.css`. Đổi màu **chữ**
nhấn (link, eyebrow) sang `#8E3B1F`; `#B5532F` chỉ dùng làm nền nút (chữ trắng 4,95:1). Lý do: chữ `#B5532F` trên
nền kem chỉ khoảng 4,2:1, không đạt 4,5:1.

## 1. Cách làm đã chọn

DOM glass (CSS `backdrop-filter`) phủ lên **một** canvas R3F cố định phía sau. Quả cầu là billboard 2 tam giác
với shader giả khối cầu (gradient vàng → xanh, viền fresnel, đốm sáng, mép mờ theo độ sâu) — không đèn, không
hậu kỳ, `flat` để màu đúng token. Không dùng `MeshTransmissionMaterial` (không khúc xạ được chữ HTML) và không dùng
khúc xạ SVG `feDisplacementMap` (chỉ chạy trên Chromium).

Phần tốn máy là blur của lớp kính đè lên nền đang chuyển động, nên giới hạn số bề mặt có blur (mục 2).

## 2. Ba tầng bề mặt

| Tầng | Lớp CSS | Dùng cho | Không dùng cho |
|---|---|---|---|
| 1. Kính (có blur 16px) | `glass` | Thanh điều hướng nổi, đầu trang môn học (kèm thanh tab), thanh công cụ nổi, ô nhập chat | Bảng, đoạn văn dài, thẻ trong lưới |
| 2. Kính giả (không blur, kem 85–93%) | `tint` | Thẻ môn học, panel bọc bảng, panel hỏi đáp, panel lộ trình | — |
| 3. Nội dung | `surface` (86%), `surface-solid` (96%) | `surface-solid`: bảng, khung đọc giáo trình, bản ghi hỏi đáp, biểu mẫu dài. `surface`: hộp thông tin nhỏ trong thẻ | — |

Quy tắc: tối đa 2–3 phần tử `glass` mỗi màn hình; pill/tab bên trong kính dùng `glass-inner` (không blur);
modal, toast, dropdown render qua portal ra ngoài phần tử `glass`.

Áp dụng cho các trang hiện có:

| Trang | `glass` | `tint` | `surface-solid` |
|---|---|---|---|
| Thư viện môn học | nav | khối tiêu đề, thẻ môn học | — |
| Giáo trình | nav, đầu trang môn | thẻ giáo trình, panel mục lục | khung đọc tiểu mục |
| Tài liệu phụ | nav, đầu trang môn | danh sách bộ slide, lưới slide | — |
| Đối chiếu (bảng) | nav, đầu trang môn | panel | bảng |
| Bản đồ 3D | nav, đầu trang môn | panel chi tiết | danh sách slide |
| Kiểm tra lệch | nav, đầu trang môn | thẻ mỗi chỗ lệch | 2 khung trích dẫn |
| Hỏi đáp | nav, ô nhập câu hỏi | panel nguồn | bản ghi hội thoại |
| Lộ trình ôn | nav, đầu trang môn | thẻ buổi ôn, panel câu hỏi | — |
| Kết quả benchmark | nav | thẻ mỗi nhóm | bảng chỉ số |

Bản đồ 3D (Alignment-Map) đã có canvas riêng: ẩn nền động trên trang này (`mode="off"`) để không chạy 2 WebGL.

## 3. Đưa vào Next.js

```
frontend/
  app/
    layout.tsx                 # root layout duy nhất (html, body, font) — KHÔNG có nền
    (marketing)/page.tsx       # trang giới thiệu 3D (US-23), không có nền cầu
    (app)/layout.tsx           # MỌI trang còn lại: <AmbientShell>{children}</AmbientShell>
    (app)/courses/...          # chuyển các route hiện có vào nhóm (app) — URL không đổi
    styles/glass.css           # từ src/glass.css
  components/ambient/
    AmbientBackground.tsx      # từ src/AmbientBackground.tsx (thêm 'use client')
    AmbientShell.tsx           # context công tắc + render nền
```

Không tạo 2 root layout (chuyển giữa 2 root layout làm tải lại cả trang).

`AmbientShell.tsx` (mẫu):

```tsx
'use client'
import dynamic from 'next/dynamic'
import { createContext, useContext, useEffect, useState } from 'react'
const AmbientBackground = dynamic(() => import('./AmbientBackground').then(m => m.AmbientBackground), { ssr: false })

type Prefs = { motion: boolean; solid: boolean; set: (p: Partial<{ motion: boolean; solid: boolean }>) => void }
const Ctx = createContext<Prefs | null>(null)
export const useAmbient = () => useContext(Ctx)!

export function AmbientShell({ children, off = false }: { children: React.ReactNode; off?: boolean }) {
  const [motion, setMotion] = useState(true)
  const [solid, setSolid] = useState(false)
  const [reduced, setReduced] = useState(false)
  useEffect(() => {
    try { const s = JSON.parse(localStorage.getItem('ambient') ?? '{}'); setMotion(s.motion ?? true); setSolid(s.solid ?? false) } catch {}
    const m = matchMedia('(prefers-reduced-motion: reduce)'); const on = () => setReduced(m.matches); on()
    m.addEventListener('change', on); return () => m.removeEventListener('change', on)
  }, [])
  useEffect(() => {
    document.documentElement.dataset.surface = solid ? 'solid' : ''
    try { localStorage.setItem('ambient', JSON.stringify({ motion, solid })) } catch {}
  }, [motion, solid])
  const set = (p: Partial<{ motion: boolean; solid: boolean }>) => { if (p.motion !== undefined) setMotion(p.motion); if (p.solid !== undefined) setSolid(p.solid) }
  return (
    <Ctx.Provider value={{ motion, solid, set }}>
      {/* lớp gradient CSS luôn có; canvas chỉ thêm khi không tắt */}
      {off ? <div className="amb-root" aria-hidden="true" /> : <AmbientBackground mode={motion ? 'on' : 'still'} reduced={reduced} />}
      <div className="relative z-[1]">{children}</div>
    </Ctx.Provider>
  )
}
```

Thanh điều hướng có 2 công tắc (WCAG 2.2.2 yêu cầu dừng được chuyển động tự chạy quá 5 giây):
"Nền chuyển động" (`motion`) và "Mặt nền đặc" (`solid`).

Thông số đã đặt sẵn trong `AmbientBackground.tsx`: `flat`, `dpr [0.75, 1]`, `antialias: false`,
`powerPreference: 'low-power'`, `frameloop="demand"` + nhịp 30 khung/giây, dừng khi tab ẩn,
`PerformanceMonitor flipflops={3}` → máy yếu tự về nền CSS tĩnh, `eventSource={document.body}` để parallax nhẹ
theo chuột mà không chặn click.

Cài thêm: không cần (three, @react-three/fiber, @react-three/drei đã có từ US-23).

## 4. Test cần có

- **Unit (Vitest):** tương phản chữ trên trường hợp xấu nhất: trộn lớp `tint` (kem 85%) và `surface-solid` (96%) với
  màu tối nhất và sáng nhất của quả cầu (`#6DB58A`, `#FDF1C8`, …), yêu cầu `ink`, `text`, `muted`, `#8E3B1F` ≥ 4,5:1.
- **E2E (Playwright mock):** trang `/` không có `canvas` nền; mọi trang trong `(app)` có đúng 1 `.amb-root`;
  tắt "Nền chuyển động" → canvas đứng yên (2 ảnh chụp cách 1 giây giống nhau); bật "Mặt nền đặc" →
  `html[data-surface=solid]` và kính thành nền đặc; `reducedMotion: 'reduce'` → đứng yên; trang Bản đồ 3D chỉ có 1 canvas WebGL.
- **Ảnh đối chiếu:** chụp 1440×900 và 390×844 của Thư viện và Đối chiếu, so với `preview/` (Chromium chạy
  `--use-angle=swiftshader --enable-unsafe-swiftshader`).

## 5. Lỗi trình duyệt cần né

- Lồng `backdrop-filter` (cha có blur/filter) làm blur của con hỏng — dùng `glass-inner`.
- Phần tử con `position: fixed` bên trong phần tử có `backdrop-filter` bị neo sai — portal ra ngoài.
- Safari vẫn cần `-webkit-backdrop-filter`.
- `prefers-reduced-transparency` không có trên Safari/Firefox — vì vậy có công tắc "Mặt nền đặc".
