---
name: e2e-from-spec
description: Chuyển các scenario giao diện trong specs/US-xx/spec.md thành test Playwright (viết trước, chạy đỏ), dùng API giả lập khi dev và API thật khi nghiệm thu, kèm ảnh chụp so sánh theo DESIGN.md. Dùng khi bắt đầu phần frontend của một US hoặc khi được gọi /e2e-from-spec US-xx.
---

# Scenario → Playwright e2e

## Cấu trúc
```
frontend/e2e/
  US-01.spec.ts      # mỗi US một file, mỗi scenario một test()
  fixtures/api/      # JSON giả lập theo plan.md
  support/mock-api.ts
playwright.config.ts # 2 project: "mock" (dev) và "live" (nghiệm thu trên bản deploy)
```

## Quy trình
1. Đọc spec và plan của US (scenario UI, `data-testid`, hợp đồng API).
2. Mỗi scenario → một `test('S-xx-n: …')`. Thao tác bằng `getByRole`, `getByLabel`, `getByTestId`; không dùng selector theo class CSS.
3. Project **mock**: chặn API bằng `page.route('**/api/**', …)`, trả JSON trong `fixtures/api/` để tạo trạng thái rỗng, đang tải (trì hoãn phản hồi), lỗi (500, 429 hết hạn mức), biên.
4. Project **live**: chỉ chạy test gắn tag `@live` (luồng chính), trỏ `BASE_URL` về bản deploy. Dùng trong `/sprint-acceptance`.
5. Chạy và **xác nhận đỏ** trước khi code frontend.
6. Ảnh chụp so sánh: chỉ cho trang đã ổn định giao diện. Dùng `await expect(page).toHaveScreenshot()` với `mask` cho thời gian, số liệu thay đổi và mọi `<canvas>`; bật `reducedMotion: 'reduce'`. Ảnh chuẩn chỉ sinh trong Docker (cùng font) và được người duyệt so với Figma trước khi commit.

## Quy tắc
- Mỗi test độc lập: tự tạo môn học/dữ liệu qua API hoặc mock, không phụ thuộc thứ tự chạy.
- Chờ theo trạng thái (`expect(...).toBeVisible()`), không dùng `waitForTimeout`.
- Văn bản tiếng Việt so khớp đúng như trong spec (mục Voice & Content của DESIGN.md).
- Nếu sau này có canvas WebGL: chạy Chromium với `--use-angle=swiftshader --enable-unsafe-swiftshader` và chờ `[data-ready="true"]`.

## Lệnh
- Dev: `cd frontend && npx playwright test --project=mock`
- Nghiệm thu: `BASE_URL=http://<máy-demo>:3000 npx playwright test --project=live`
