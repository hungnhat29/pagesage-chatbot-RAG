# Plan — US-23 Trang giới thiệu 3D kể chuyện theo cuộn

## API / DB
- Không có API mới, không có migration. Landing tĩnh: không gọi `/api` (S-23-9, giữ S-22-L).

## Phụ thuộc (cài đúng phiên bản, theo lệnh bàn giao)
```
npm i three@0.185.1 @react-three/fiber@9.7.0 @react-three/drei@10.7.8
npm i -D @types/three@0.185.4
```
- `troika-three-text` đi kèm drei. `StoryWorld.tsx` import trực tiếp gói này, nên sau khi cài phải kiểm nó có trong `node_modules`. Nếu `tsc` báo thiếu kiểu thì thêm khai báo vào `types.d.ts` của bản bàn giao. Không thêm gói khác.

## Cấu trúc frontend
```
frontend/
  app/
    layout.tsx                 # chỉ html/body/font/globals (bỏ header + main)
    page.tsx                   # landing: dynamic(() => import('@/components/landing3d/story/StoryLanding').then(m => m.StoryLanding), { ssr: false, loading })
    (app)/layout.tsx           # header + MainNav + <main> như layout cũ
    (app)/courses/**           # chuyển từ app/courses (URL không đổi)
    (app)/results/**           # chuyển từ app/results
  components/landing3d/        # chép nguyên từ design/handoff/landing-3d/src
    World.tsx  mapData.ts  paper.tsx  tokens.ts  types.d.ts
    story/StoryLanding.tsx     # + 'use client'; bỏ <style>{CSS}</style>; className gốc thêm styles.root; href theo route thật
    story/StoryWorld.tsx       # GIỮ NGUYÊN
    story/data.ts              # GIỮ NGUYÊN (trừ khi câu hỏi mở 1 chọn phương án A: chỉ sửa giá trị)
    story/StoryLanding.module.css  # thay styles.ts
  public/fonts/BeVietnamPro_600SemiBold.ttf
```
- Không chép `story/main.tsx` (chỉ dùng cho preview).
- `StoryLanding` nhận `fontUrl="/fonts/BeVietnamPro_600SemiBold.ttf"`, `libraryHref="/courses"`. Logo đổi `href` sang `/`. "Kết quả benchmark" giữ `/results`.

## CSS module (thay `styles.ts`)
- `.root` là lớp cục bộ duy nhất, gắn cùng `gt-root`. Mọi luật khác viết `.root :global(.gt-…)` để markup và tên lớp `gt-*` giữ nguyên, CSS module vẫn "pure". `@keyframes gt-in` cục bộ.
- Thay giá trị cứng bằng token (`tokens.css`):

| styles.ts | token |
|---|---|
| `#F7F4EA` `#EEF0E4` `#FFFFFF` `#ECE6D3` `#DDD5BF` | `--color-bg` `--color-sky` `--color-surface` `--color-line` `--color-line-strong` |
| `#231B16` `#3B2F27` `#6E5F53` | `--color-ink` `--color-text` `--color-muted` |
| `#B5532F` `#8E3B1F` `#FBEDE6` `#8D9059` `#654D3E` | `--color-accent` `--color-accent-hover` `--color-accent-tint` `--color-secondary` `--color-primary` |
| `#F1EDE0` (`tone-muted`, nền `code`) | `--color-surface-muted` |
| `tone-ok/conflict/out/notin` | `--color-status-{success,conflict,warning,info}-{bg,text}` |
| `#F5EECD` `#D9DBBC` (fallback) | `--color-neutral` `--color-ground-3d` |
| `rgba(255,255,255,.96/.92)` | `color-mix(in srgb, var(--color-surface) 96%/92%, transparent)` |
| `rgba(35,27,22,.18/.45/.12)` | `color-mix(in srgb, var(--color-ink) 18%/45%/12%, transparent)` |
| `rgba(181,83,47,.2)` | `color-mix(in srgb, var(--color-accent) 20%, transparent)` |
| bóng `--float` / `--raise` | `--shadow-float` / `--shadow-raise` |
| `cubic-bezier(.2,.8,.2,1)` | `--ease-base` |
| `.2s` / `.25s` | `--duration-base` (200 ms) |
| `.32s` / `.35s` | `--duration-enter` (320 ms) |
| `.6s` (canvas hiện dần) | `--duration-camera` (900 ms) |
| `'Be Vietnam Pro'` / `'JetBrains Mono'` | `--font-body` / `--font-code` |
| bo 16 / 10 / 6 / 999 | `--radius-lg` / `--radius-sm` / `--radius-xs` / `--radius-full` |

- Thời lượng 250/350/600 ms đổi sang 200/320/900 ms là sai khác nhỏ duy nhất so với bản chuẩn. Ảnh S-23-8 chụp ở chế độ giảm chuyển động nên không bị ảnh hưởng.

## Test (Playwright)
- `playwright.config.ts`: mọi project chạy Chromium với `launchOptions.args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader']` (cả `mock` và `live`). Nếu WebGL vẫn không tạo được thì sửa cấu hình test (cờ khác, `--ignore-gpu-blocklist`, channel), **không** đổi yêu cầu hay thay 3D bằng CSS.
- `e2e/US-23.spec.ts` (project `mock`): S-23-1…9, E/L/X1/X2/B. Test chuyển động dùng `test.use({ reducedMotion: 'no-preference' })` (cấu hình chung đang `reduce`).
- Chờ ổn định: `.gt-stage.is-ready`, rồi chụp canvas lặp lại tới khi 2 lần liền nhau giống nhau (tối đa 3 s). `frameloop="demand"` nên cảnh ngừng vẽ khi đứng yên.
- Cuộn tới vị trí f: tính tâm thẻ bước i và i+1 bằng `getBoundingClientRect`, rồi `window.scrollTo` sao cho mốc 50% cửa sổ nằm ở `mid_i + f·(mid_{i+1} − mid_i)`.
- Đếm Worker: `addInitScript` bọc `window.Worker`. Tắt WebGL (S-23-X1): `addInitScript` ghi đè `HTMLCanvasElement.prototype.getContext` trả `null` cho `webgl`/`webgl2`.
- **Ảnh chuẩn (S-23-8):** `e2e/support/landing3d-baseline.ts` (chạy tay, `UPDATE_LANDING_BASELINE=1`) mở `design/handoff/landing-3d/preview/index.html` qua `file://`, chặn `fonts.googleapis.com` và trả CSS `@font-face` trỏ tới tệp `@fontsource` cục bộ (cùng font với app). Chụp 3 khổ × 6 bước vào `e2e/US-23.spec.ts-snapshots/landing-<khổ>-<bước>-mock-win32.png`. `US-23.spec.ts` so trang `/` với các ảnh này (`maxDiffPixelRatio: 0.01`, `animations: 'disabled'`, `reducedMotion: 'reduce'`). Không chạy `--update-snapshots` cho test này.
- Sửa test cũ theo spec mới (không xóa để cho qua):
  - US-22 spec v5: R-22-6 → "thay bởi US-23". S-22-1 và phần landing của S-22-B **chuyển** sang S-23-4/5/9. Test `US-22.spec.ts` S-22-1, S-22-B ×2 bỏ khỏi US-22 vì các scenario đó không còn trong spec US-22; hành vi tương ứng có test S-23 mang ID mới. S-22-L, S-22-2 giữ, sửa selector theo DOM mới.
  - Demo giả lập S-22-3 bước 1 (landing) và `@demo` S-22-4 bước 1: giữ "Mở thư viện môn học" → `/courses`, bỏ kiểm "không có `<canvas>`".
- Vitest: không có (logic nằm trong component bàn giao, giữ nguyên). Kiểm bằng e2e.

## Tài liệu
- `CLAUDE.md`: bỏ dòng "Cảnh 3D (sau 3 sprint) — chưa dùng trong 3 sprint này" (3 sprint đã xong). Thêm: landing `/` là ngoại lệ duy nhất được dùng canvas 3D, trang dữ liệu vẫn không dùng.
- `design/DESIGN.md` mục Motion: hệ số giảm chấn 6/giây cho camera landing (câu hỏi mở 3).
- Skill `design-guard`: miễn trừ màu vật liệu/đèn trong `components/landing3d/**` (câu hỏi mở 4).
- `docs/DEMO.md` bước 1: nói về cảnh 3D. README: tính năng + phụ thuộc mới.

## Rủi ro
- **WebGL trong CI/headless:** swiftshader chậm. Có thể cần tăng timeout test US-23 lên 60 s và `dpr` thực tế bằng 1 (DPR của trình duyệt test = 1).
- **Ảnh lệch giữa preview và app:** bản chuẩn đóng gói bằng esbuild, app bằng Next/Turbopack, cùng phiên bản thư viện thì hình giống nhau. Phần dễ lệch là font chữ DOM, đã xử lý bằng cách cho cả hai dùng `@fontsource`. Nếu vẫn quá 1% thì tìm nguyên nhân, không nới ngưỡng.
- **SSR tắt:** h1 không có trong HTML ban đầu (SEO). Ghi vào Giới hạn của README.
- **Route group:** chuyển thư mục `courses/`, `results/` có thể làm lệch import tương đối. Sau khi chuyển phải chạy lại toàn bộ e2e mock.
- **Dung lượng:** three + drei làm tăng bundle (đo bằng `next build` và ghi vào README). Chỉ tải ở `/` (dynamic import).
