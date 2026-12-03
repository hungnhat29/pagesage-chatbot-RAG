---
name: sprint-acceptance
description: Deploy bản cuối sprint bằng Docker Compose lên máy demo, seed dữ liệu demo, chạy toàn bộ e2e trên bản deploy và lập biên bản nghiệm thu từng AC có bằng chứng. Dùng chiều ngày thứ 2 của mỗi sprint, hoặc khi được gọi /sprint-acceptance S1|S2|S3.
---

# Deploy và nghiệm thu cuối sprint

## Điều kiện vào
- Mọi task Must của sprint đã merge vào `main`, CI xanh.
- Mọi spec của sprint có `status: approved` và mọi dòng trong `tasks.md` đã `[x]` (hoặc ghi rõ bị cắt).

## Các bước
1. **Đóng băng:** tạo nhánh `release/S<n>` từ `main`.
2. **Deploy:** trên máy demo, `git pull && make deploy` (build image, `docker compose up -d`). Chờ `/health` và trang chủ trả 200.
3. **Seed:** `make seed` tạo môn demo đã xử lý sẵn (giáo trình + slide của sprint). Ghi thời gian xử lý thật.
4. **Hồi quy:** `BASE_URL=<máy demo> npx playwright test --project=live` cho **mọi sprint đến hiện tại**, không chỉ sprint này. Hồi quy đỏ thì sprint chưa đạt.
5. **Nghiệm thu từng AC:** tạo `docs/sprints/sprint-<n>/ACCEPTANCE.md` từ `docs/sprints/ACCEPTANCE_TEMPLATE.md`. Với mỗi AC Must của sprint, ghi Đạt / Chưa đạt, bằng chứng (tên test e2e, ảnh trong `docs/sprints/sprint-<n>/evidence/`, hoặc file kết quả eval) và người kiểm (khác người làm).
6. **Số liệu:** nếu sprint có eval, chạy `/rag-eval` tương ứng và dán bảng chỉ số.
7. **Gắn tag:** `v0.<n>` (S3 là `v1.0`); ghi changelog ngắn: US đã xong, US bị cắt, lỗi tồn đọng.
8. **Dự phòng:** `make dump` lưu DB vào `backups/S<n>.sql.gz` (không commit nếu chứa nội dung sách).

## Quy tắc
- Không nghiệm thu bằng lời: AC không có bằng chứng là Chưa đạt.
- AC Chưa đạt thì sửa trước buổi review, hoặc chuyển thành task sprint sau và ghi rõ trong ACCEPTANCE.md.
- Không đổi AC lúc nghiệm thu; muốn đổi thì qua `/sdd-spec` và người duyệt.
