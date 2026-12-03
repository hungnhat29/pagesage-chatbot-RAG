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
