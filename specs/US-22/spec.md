---
id: US-22
title: Demo trọn luồng trên bản deploy (gồm landing page)
sprint: S3
status: approved     # draft → review → approved
version: 5
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 3", 2026-12-06) — cần chủ dự án đọc lại ở buổi review S3
priority: Must
---

# US-22 — Demo trọn luồng trên bản deploy

## Bối cảnh
Là nhóm dự án, chúng tôi cần một kịch bản demo 10 phút chạy ổn định từ trang giới thiệu tới kết quả benchmark, trên bản deploy có môn demo dựng sẵn, để nghiệm thu không phụ thuộc may rủi.

**Cách demo khi xong:** Mở web (landing) → Mở thư viện → môn "CTDL&GT Java" dựng sẵn → Giáo trình (6.1 tr. 226) → Tài liệu phụ (2A-Stacks 19 slide, danh sách đọc) → Đối chiếu (slide 7 ngoài danh sách đọc, slide 13 không có trong sách) → Kiểm tra lệch (slide 5, chọn "Theo sách") → Hỏi 2 câu (pop() và Kubernetes) → Kết quả benchmark. Kịch bản: `docs/DEMO.md`.

**Phụ thuộc:** US-01, 02, 06, 08, 11, 12, 17–19. **Giao diện:** artboard `Landing.dc.html` **không canvas 3D** (CLAUDE.md: R3F chưa dùng trong 3 sprint) — dùng minh họa CSS phẳng (DESIGN.md mục 3D "Dự phòng").

## Requirement (từ AC)
- **R-22-1:** Bản deploy Docker Compose chạy kịch bản demo 10 phút 3 lần liên tiếp không lỗi chặn (máy demo công khai chưa có → máy dev, ghi rõ).
- **R-22-2:** Có môn demo dựng sẵn (không chờ xử lý sách lúc demo): sách + 2 bộ slide đã xử lý, đối chiếu + rà soát đã chạy.
- **R-22-3:** e2e Playwright của 3 sprint chạy xanh trên bản deploy.
- **R-22-4:** Có dump DB khôi phục nhanh (`make dump` / `make restore`, Windows `dump.bat` / `restore.bat`; `backups/` không commit) và video 5–7 phút dự phòng (người dùng quay).
- **R-22-5:** README đủ để dựng lại và chạy lại benchmark; có mục Giới hạn.
- **R-22-6 (landing):** **Thay bởi US-23** (trang giới thiệu 3D kể chuyện theo cuộn, `specs/US-23`). US-22 chỉ giữ: thư viện môn học ở `/courses` (S-22-2) và landing không gọi API (S-22-L).
- **R-22-7 (giả lập):** Kịch bản demo chạy giả lập tự động (API giả) ở 375, 768, 1440 px: mọi bước hiện đúng nội dung theo spec các US, không tràn ngang, không lỗi console.

## Scenario
### S-22-1 (R-22-6) — Landing
- **Chuyển sang US-23** (S-23-4, S-23-9). Không còn test S-22-1.

### S-22-2 (R-22-6) — Thư viện ở `/courses`
- **When** bấm "Mở thư viện môn học" / logo dẫn về `/`, "Thư viện môn học" trên thanh điều hướng dẫn `/courses`
- **Then** trang thư viện như US-01 (mọi scenario US-01 giữ nguyên, chỉ đổi đường dẫn); "← Thư viện môn học" ở trang môn dẫn `/courses`.

### S-22-3 (R-22-7) — Kịch bản demo giả lập 3 khổ màn hình
- **Given** API giả theo fixture của các US
- **When** chạy `e2e/US-22.spec.ts` ở 375, 768, 1440 px
- **Then** đi đủ 9 bước demo, mỗi bước kiểm nội dung chính theo spec, `document.documentElement.scrollWidth ≤ window.innerWidth` (không tràn ngang), không có lỗi console; lưu ảnh từng bước vào `docs/sprints/sprint-3/evidence/demo-<khổ>-<bước>.png` khi đặt `DEMO_SHOTS`.

### S-22-4 (R-22-1, R-22-2, R-22-3) — Demo thật 3 lần
- **Given** bản deploy có môn demo dựng sẵn (`DEMO_COURSE`)
- **When** `npx playwright test --project=live -g "@demo" --repeat-each=3`
- **Then** 3/3 lượt xanh; tổng thời gian mỗi lượt ≤ 10 phút; cùng với các test `@live` của S1–S2.

### Trạng thái bắt buộc
- **S-22-E:** môn demo chưa có → `docs/DEMO.md` mục "Dựng môn demo" (seed + đối chiếu + rà soát) và khôi phục từ dump.
- **S-22-L:** landing không cần dữ liệu máy chủ (tĩnh): không gọi `/api`, h1 hiện khi chunk landing tải xong (US-23 S-23-L).
- **S-22-X:** Gemini quá tải lúc demo → kịch bản có phương án dự phòng (câu đã hỏi trước, video).
- **S-22-B:** màn 375 px: bảng dài cuộn ngang trong thẻ, trang không tràn. Phần bố cục landing màn hẹp **chuyển sang US-23** (S-23-5).

## Ngoài phạm vi
- Cảnh 3D của landing: làm ở US-23. Bản đồ 3D trên trang dữ liệu, sửa ánh xạ tay: ngoài phạm vi.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-06 | Landing (không 3D), thư viện chuyển /courses, kịch bản demo giả lập 3 khổ + demo thật 3 lần | Chủ dự án (ủy quyền) |
| 3 | 2026-12-06 | S-22-B cụ thể hóa bố cục landing màn hẹp (`step-facts`) sau khi demo giả lập 375 px cho thấy bảng số liệu nằm trên hero; R-22-4 thêm lệnh khôi phục | Chủ dự án (ủy quyền) |
| 4 | 2026-12-06 | Sửa số liệu landing: Stacks 3 có hạng 1 là 6.1 tr. 226 (không phải 6.1.1); bước 1 đổi sang Stacks 4 "Operations on a stack" → 6.1.1 tr. 227 (soát lại với DB khi viết spec US-14) | Chủ dự án (ủy quyền) |
| 5 | 2026-12-06 | R-22-6 thay bởi US-23 (landing 3D); S-22-1 và phần landing của S-22-B chuyển sang US-23; S-22-L theo tải động | Chủ dự án (duyệt US-23) |
