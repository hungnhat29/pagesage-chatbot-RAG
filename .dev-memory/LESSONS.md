# LESSONS

## Quy tac dang ap dung
<!-- tối đa 15 dòng, mỗi dòng: [L-id] quy tắc ngắn (pha áp dụng) -->
- [L-003] Frontend trên Windows: chạy vitest/playwright từ PowerShell `Set-Location 'D:\duanlinhtinh\mockprj\frontend'` (ổ CHỮ HOA). Cwd `d:\` làm vitest nạp 2 bản module → "failed to find the current suite"/"Invalid Chai property" (P4)
- [L-002] Không chạy `mvn test` song song với `docker compose build` — máy hết RAM/paging file, JVM crash (hs_err_pid*.log). Đợi build xong (P4/P6)
- [L-001] Tạo file nhiều dòng bằng Write tool, không dùng heredoc bash chứa nháy đơn lồng nhau (G-002) (mọi pha)
- [L-004] Locator e2e theo `data-*` phải đặt trên phần tử KHÔNG bao mục con (vd TocTree: toc-item bọc nút, không bọc `<ul>` con), nếu không strict mode bắt trùng (P4)
- [L-005] Thông điệp lỗi khi TẢI trang: 5xx/mạng → câu chung của spec, chỉ 4xx mới hiện message backend (`loadErrorMessage`) (P4)
- [L-007] Fixture tổng hợp có thể che lỗi: luôn chạy thêm test cục bộ trên tài liệu thật (RealBookTest) — sách Goodrich thật chỉ có bookmark 2 cấp (P4/P6)
- [L-008] Free tier embedding giới hạn theo TOKEN/phút (30k), không chỉ request: giới hạn bằng EmbeddingRateLimiter + chờ-thử-lại 429, không dùng nghỉ cố định (P4)
- [L-010] KHÔNG sửa file bằng PowerShell Get-Content/Set-Content (5.1 đọc ANSI → hỏng tiếng Việt + BOM); dùng Edit/Write hoặc python utf-8 (mọi pha)
- [L-009] Slide thật có chân trang/số trang lặp trên mọi slide và slide thiếu ô tiêu đề — luôn chạy RealSlidesTest; bỏ placeholder FOOTER/SLIDE_NUMBER/DATETIME (P4)
- [L-006] Assert trạng thái ngay sau thao tác kích hoạt job nền phải chấp nhận cả trạng thái kết thúc (job nhỏ xong rất nhanh) — ghi rõ trong spec (P2)

## Nhat ky
### L-001 | count: 1 | lần cuối: 2026-12-01 | nguồn: tự phát hiện | trạng thái: rule (đã có G-002)
- Trigger: tạo nhiều file test frontend bằng một lệnh bash heredoc
- Sai: bash báo "unexpected EOF while looking for matching `''" — không file nào được tạo
- Nguyên nhân gốc: nháy đơn trong nội dung + chuỗi echo '...' lồng nhau
- Quy tắc: dùng Write tool cho file nhiều dòng
- Kiểm: file tồn tại sau lệnh

### L-002 | count: 1 | lần cuối: 2026-12-01 | nguồn: tự phát hiện | trạng thái: active
- Trigger: chạy `mvn test` khi `docker compose build` (maven + next build trong container) đang chạy nền
- Sai: JVM "insufficient memory… paging file is too small", để lại hs_err_pid/replay_pid log
- Nguyên nhân gốc: RAM máy không đủ cho 3 JVM/Node build cùng lúc
- Quy tắc: tuần tự hóa build Docker và test
- Kiểm: không có hs_err_pid*.log trong backend/

### L-003 | count: 1 | lần cuối: 2026-12-01 | nguồn: tự phát hiện | trạng thái: rule
- Trigger: `npx vitest run` từ Git Bash ở `/d/...` (Node thấy cwd `d:\`)
- Sai: Vitest nạp setup/test với đường dẫn `D:/` và `d:/` khác nhau → 2 instance → hook/matcher không gắn
- Nguyên nhân gốc: Windows không phân biệt hoa/thường ổ đĩa nhưng cache module của Vite thì có
- Quy tắc: chạy từ PowerShell với `Set-Location 'D:\…'`
- Kiểm: "Test Files N passed"

### L-004 | count: 1 | lần cuối: 2026-12-01 | nguồn: e2e đỏ S-01-11 | trạng thái: active
- Trigger: e2e `locator('[data-number="6.1"]').getByTestId('toc-page')`
- Sai: trùng 3 phần tử vì `<li data-number>` bao cả mục con
- Nguyên nhân gốc: đặt data-* trên phần tử chứa cây con
- Quy tắc: data-testid/data-* gắn trên khối riêng của mục; sửa component, không nới test
- Kiểm: e2e S-01-11 xanh, Vitest TocTree xanh

### L-005 | count: 1 | lần cuối: 2026-12-01 | nguồn: e2e đỏ S-01-X | trạng thái: active
- Trigger: API danh sách môn trả 500
- Sai: UI hiện nguyên message backend thay vì "Không tải được dữ liệu. Bạn thử tải lại trang."
- Nguyên nhân gốc: dùng e.message cho mọi lỗi
- Quy tắc: `loadErrorMessage()` trong lib/api.ts
- Kiểm: Vitest loadErrorMessage + e2e S-01-X

### L-006 | count: 1 | lần cuối: 2026-12-01 | nguồn: tự phát hiện khi viết test S-01-1 | trạng thái: active
- Trigger: spec S-01-1 yêu cầu status=PROCESSING ngay sau upload
- Sai: test sẽ chập chờn vì job nền xử lý tệp nhỏ xong trước khi GET
- Nguyên nhân gốc: spec mô tả trạng thái phụ thuộc thời gian
- Quy tắc: sửa spec (v3) chấp nhận PROCESSING|READY; kiểm tiến độ ở scenario riêng (S-01-4)
- Kiểm: DocumentUploadContractTest ổn định qua nhiều lần chạy

### L-007 | count: 1 | lần cuối: 2026-12-06 | nguồn: soát US-14 trên DB thật | trạng thái: active
- Trigger: restart/rebuild Docker khi đang có job (đối chiếu, rà soát) chạy
- Sai: job bị đánh FAILED "Máy chủ khởi động lại…"; trang đọc trạng thái job MỚI NHẤT nên tab Đối chiếu/Lộ trình báo lỗi dù kết quả cũ còn nguyên — môn demo hỏng ở bước 5, dump cũng mang lỗi
- Nguyên nhân gốc: kiểm môn demo bằng dữ liệu DB, không bằng trạng thái job/giao diện
- Quy tắc: trước khi dump hoặc demo, truy vấn job mới nhất từng (tài liệu, loại) của môn demo phải DONE; chạy lại đối chiếu nếu cần (không gọi Gemini)
- Kiểm: docs/DEMO.md mục 1.3; truy vấn `distinct on (document_id, type)` trên bảng job

### L-008 | count: 1 | lần cuối: 2026-12-06 | nguồn: spec US-22 v4, US-14 v3 | trạng thái: active
- Trigger: viết số liệu cụ thể vào spec/landing ("Stacks 3 → 6.1.1", "slide Queues → 6.2")
- Sai: số do suy đoán, không truy vấn → landing ghi sai số "đo thật"; test contract đỏ vì dữ liệu fixture
- Quy tắc: mọi số trong spec/landing phải truy được về truy vấn DB hoặc eval/results; với fixture, chạy hệ thống một lần để lấy số thật trước khi viết Then

### L-009 | count: 1 | lần cuối: 2026-12-06 | nguồn: nghiệm thu S3 (`@demo` live đỏ bước 9) | trạng thái: active
- Trigger: tệp tĩnh trong `frontend/public/` (vd `/eval/results.json`) + Docker image Next `output: "standalone"`
- Sai: standalone KHÔNG kèm `public/`. Dev server và e2e mock vẫn chạy (mock chặn fetch), nhưng trên Docker trả 404 → trang Kết quả trống. Tệp còn chưa từng được commit
- Quy tắc: thêm tệp vào `public/` → kiểm `curl <docker>/<đường dẫn>` = 200 và `git ls-files` có tệp; e2e mock chặn route thì phải có thêm ít nhất 1 test live chạm route đó
- Kiểm: `frontend/Dockerfile` có `COPY --from=build /app/public ./public`; S-22-4 `@demo` bước 9

### L-010 | count: 1 | lần cuối: 2026-12-06 | nguồn: US-19 spec v3 (S-19-R) | trạng thái: active
- Trigger: kiểm responsive bằng "trang không tràn ngang" (`scrollWidth` của document)
- Sai: bảng `min-w-*` trong `overflow-x-auto` thì trang không tràn, nhưng cột cuối bị cắt khỏi khung nhìn. Ở 375 px nhãn verdict/ghi chú bị che, demo giả lập vẫn xanh
- Quy tắc: với bảng/khối dữ liệu, test responsive phải kiểm phần tử QUAN TRỌNG (nhãn, giá trị) nằm trọn trong thẻ, không chỉ tràn trang; dưới 640 px ưu tiên xếp dọc thay vì cuộn ngang. Bỏ qua phần tử sr-only (rộng 1 px) khi đếm khung cuộn
- Kiểm: `e2e/US-19.spec.ts` S-19-R; soát ảnh Docker 375 px trước nghiệm thu

### L-011 | count: 1 | lần cuối: 2026-12-06 | nguồn: lượt QA 50 câu + soát DB trước dump | trạng thái: active
- Trigger: chạy benchmark (`eval-discrepancy`) hoặc `e2e-live` trên DB có môn demo
- Sai: `eval-discrepancy` tải deck tổng hợp vào môn demo, deck chen vào "Slide nói khác" của hỏi đáp; `e2e-live` để lại môn `… live <số>`; tải lỗi để lại thẻ trùng tên "CTDL&GT Java" → người trình bày dễ bấm nhầm. DEMO.md từng ghi sai "không ảnh hưởng demo"
- Quy tắc: trước khi dump/demo, kiểm `select id, name from course` chỉ còn môn demo và môn demo không còn deck `eval-*`; dump `pre-clean` trước khi xóa
- Kiểm: docs/DEMO.md mục 4 (bước 5 + "Lưu ý benchmark")

### L-012 | count: 1 | lần cuối: 2026-12-06 | nguồn: US-23 e2e landing 3D | trạng thái: active
- Trigger: e2e cho canvas WebGL (R3F `frameloop="demand"`) chạy swiftshader trong Playwright
- Sai: (1) `locator('canvas').screenshot()` chụp cả HTML đè lên vùng canvas (thẻ chữ cuộn, thanh fill) → ảnh đổi theo vị trí cuộn dù camera đứng yên; (2) giảm chấn dừng ở sai số 0,002 nên ảnh "đứng yên" không trùng từng bit giữa 2 lần cuộn; (3) swiftshader ~150 ms/khung, hội tụ ~15 s, chờ 10 s là trượt; (4) giữ `/_next/static/chunks/**` để giả lập chunk chậm thì giữ cả CSS (Next 16 đặt .css ở đó) → khung chờ cao 0
- Quy tắc: ảnh canvas chụp với `style` ẩn lớp phủ; so "giống" theo YIQ ≤ 1% (như toHaveScreenshot) trừ khi camera nhảy thẳng (reduced-motion); chờ ổn định ≥ 45 s; route giữ chunk chỉ lọc `.js`; luôn đặt viewport trong test so kích thước
- Kiểm: `frontend/e2e/support/landing3d.ts` (`canvasShot`, `same`, `stableCanvas`)

### L-013 | count: 1 | lần cuối: 2026-12-06 | nguồn: US-23 cài R3F | trạng thái: active
- Trigger: cài gói có peer hẹp hơn phiên bản app (fiber 9.7.0 peer react <19.3, app 19.3.1)
- Sai: `--legacy-peer-deps` toàn dự án làm `npm ci` trong Docker phụ thuộc cờ ngầm
- Quy tắc: dùng `overrides` cho riêng gói trong package.json; kiểm `docker compose build frontend` (npm ci) qua và e2e (kể cả so ảnh) xanh
