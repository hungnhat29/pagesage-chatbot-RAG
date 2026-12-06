# Bàn giao: Trang giới thiệu 3D kể chuyện theo cuộn

Bản chạy thật (mở toàn màn hình, thử kéo cửa sổ hẹp lại): https://claude.ai/artifact/LB77K5VoMvCPyrvrsE5hbw
Xem offline: mở `preview/index.html` bằng trình duyệt (chạy được cả từ file://, font 3D đã nhúng sẵn).

## Vì sao bản trước ra "bẩn"
1. `CLAUDE.md` ghi "Cảnh 3D (sau 3 sprint) — chưa dùng trong 3 sprint này", và spec US-22 R-22-6 chốt trang giới thiệu
   **không dùng canvas 3D**. Nên Claude Code làm đúng spec: thay 3D bằng ô CSS phẳng. Lỗi nằm ở yêu cầu, không ở R3F.
2. File `.dc.html` của Claude Design là bản vẽ, không phải code chạy được trong Next.js; nó không mang theo cách cuộn, camera, responsive.
3. Bản 3D cũ có 3 lỗi của mình: canvas không lớn theo màn hình (đo sai phần tử), sân khấu không dính khi cuộn
   (`overflow: hidden` ở thẻ cha), camera nhảy theo bước thay vì chạy theo vị trí cuộn.

## Bản này làm khác thế nào (học từ TimBrik — trang đó cũng dùng three.js)
- Sân khấu `position: sticky` cao `100svh - header`, canvas R3F `<Canvas>` tự đo theo khung → đúng mọi kích thước.
- Tiến độ cuộn p là số thực 0..5 (không phải số bước). Camera nội suy smoothstep giữa hai tư thế, rồi giảm chấn mũ
  (hệ số 6/giây). Camera đứng yên khi thẻ ở giữa màn hình (vùng giữ 22%).
- Khung hình dời bằng `camera.setViewOffset` (vật nằm lệch phải trên màn rộng, lệch lên trên màn hẹp) nên không méo phối cảnh.
- Độ nhấn từng vật, viền chọn, biển nâng lên đều là hàm liên tục của p → mờ/hiện mượt, không giật.
- `frameloop="demand"`: chỉ vẽ khi cuộn hoặc camera còn trôi.
- Lớp HUD (pill, bảng số, timeline) nằm trên thẻ chữ; thanh timeline chạy liên tục theo p.
- ≤ 760px: thẻ chữ thành tấm đáy, bảng số gọn 2 dòng, timeline chỉ hiện nhãn bước hiện tại.
- `prefers-reduced-motion`: camera nhảy thẳng, tắt hiệu ứng thẻ. Không có WebGL: hiện minh họa CSS.

## Lưu ý khi nhúng (đã gặp trên Claude)
- CSP của trang nhúng chặn `fetch('data:…')` và có thể chặn `importScripts(blob:)` trong worker. Vì vậy:
  font chữ 3D là **tệp cùng nguồn** (`/fonts/...ttf`), troika dựng chữ ở luồng chính (`configureTextBuilder({ useWorker: false })`),
  mỗi nhãn chữ có `Suspense` riêng (font lỗi chỉ mất chữ, cảnh vẫn hiện), và sân khấu hiện ngay khi WebGL tạo xong (`onCreated`).
- Next.js mặc định không đặt CSP chặt; nếu dự án thêm CSP, cho phép `connect-src 'self'`.

## Cấu trúc
- `src/story/StoryLanding.tsx` — trang (DOM, cuộn, HUD). Nhận `fontUrl`, `libraryHref`.
- `src/story/StoryWorld.tsx` — cảnh 3D, camera theo tiến độ.
- `src/story/data.ts` — 6 bước kể chuyện (dữ liệu mô phỏng thật). `styles.ts` — CSS theo DESIGN.md v2.
- `src/World.tsx`, `mapData.ts`, `paper.tsx` — bố cục thị trấn, dữ liệu, tiện ích (dùng chung với bản đồ đối chiếu).
- Build preview: `npm i && npx esbuild src/story/main.tsx --bundle --minify --format=iife --jsx=automatic --loader:.ttf=dataurl --define:process.env.NODE_ENV='"production"' --outfile=preview/story.js`

## Đưa vào frontend Next.js (việc của một US mới, theo SDD + TDD)
1. Sửa `CLAUDE.md`: bỏ dòng "Cảnh 3D chưa dùng trong 3 sprint này" (3 sprint đã xong) và mở `/sdd-spec` cho US trang giới thiệu 3D;
   lấy mục "Bản này làm khác thế nào" ở trên làm tiêu chí chấp nhận.
2. `npm i three@0.185.1 @react-three/fiber@9.7.0 @react-three/drei@10.7.8` và `-D @types/three@0.185.4`.
3. Chép `src/` vào `frontend/components/landing3d/`, thêm `'use client'` ở đầu `StoryLanding.tsx`.
4. Font: chép `assets/BeVietnamPro_600SemiBold.ttf` vào `frontend/public/fonts/`, truyền `fontUrl="/fonts/BeVietnamPro_600SemiBold.ttf"`.
5. Trang: `const StoryLanding = dynamic(() => import('@/components/landing3d/story/StoryLanding').then(m => m.StoryLanding), { ssr: false })`.
6. Test e2e: chụp ở 1440×900, 2200×1200, 390×844 tại 5 vị trí cuộn (xem `preview/` làm ảnh chuẩn); kiểm tra canvas có `width` bằng khung.
