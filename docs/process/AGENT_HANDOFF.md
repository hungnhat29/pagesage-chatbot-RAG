# Giao task cho agent phụ (Gemini 3.8 / Antigravity)

Quy trình ở `docs/process/SDD-TDD.md` mục 8–9. Mỗi task giao đi = một file `docs/sprints/sprint-<n>/handoff/T-xx.md` chép từ mẫu dưới. Brief phải tự đủ: agent phụ chỉ đọc brief và các file được liệt kê.

---

## Mẫu brief

```markdown
# T-xx — <tên task>
US: US-xx · Scenario: S-xx-a, S-xx-b · Nhánh: agent/T-xx-<mô-tả> (từ feat/US-xx-<mô-tả>)
Worktree: D:\duanlinhtinh\mockprj-agent

## Mục tiêu
<1–3 câu: làm gì, cho ai thấy gì>

## Đọc trước
- specs/US-xx/spec.md (chỉ các scenario ở trên), specs/US-xx/plan.md (hợp đồng API, data-testid)
- design/DESIGN.md (nếu là giao diện)
- <file mẫu để bắt chước, vd frontend/e2e/US-01.spec.ts, frontend/e2e/support/mock-api.ts>

## Được sửa / tạo
- <danh sách đường dẫn hoặc thư mục>

## CẤM
- Sửa specs/**, eval/thresholds.yaml, backend/src/main/**, prompt trong resources/prompts/**
- Sửa, xóa, skip (`.skip`, `test.fixme`, `@Disabled`) test có sẵn để cho qua
- Thêm màu/font/bóng/easing ngoài token DESIGN.md; dùng class `[...]` tùy ý hoặc mã hex
- Gọi Gemini thật trong test; commit .env, khóa API, sách/slide đầy đủ
- Push lên main hoặc merge nhánh US

## Lệnh kiểm (chạy từ PowerShell, `Set-Location 'D:\duanlinhtinh\mockprj-agent\frontend'`)
- <vd: npx vitest run · npx eslint . · npx tsc --noEmit · npx playwright test --project=mock e2e/US-xx.spec.ts>

## Xong khi
- <điều kiện máy kiểm được, vd "12 test có Scenario ID, đỏ với lỗi 'locator not found' / 404 — không đỏ vì lỗi cú pháp">

## Commit
`test(US-xx): S-xx-n …` / `feat(US-xx): S-xx-n …` / `data(US-xx): …` — một commit mỗi scenario hoặc cụm nhỏ.

## Review (Claude ghi)
- Vòng 1: <đạt / trả lại + lý do>
```

---

## Checklist review của Claude
- [ ] `git diff feat/US-xx...agent/T-xx --stat` chỉ chạm file trong mục "Được sửa / tạo".
- [ ] Không có test bị sửa yếu đi, xóa, hay skip; không có `expect` bị nới.
- [ ] Mỗi test/khối mang đúng Scenario ID; đủ scenario trong brief.
- [ ] Chạy lại toàn bộ "Lệnh kiểm" trên worktree: kết quả khớp "Xong khi" (đỏ đúng lý do với task test đỏ; xanh với task code).
- [ ] Giao diện: `/design-guard` sạch; data-testid đúng `plan.md`; thông điệp nguyên văn từ spec.
- [ ] Dữ liệu gold: mỗi dòng có nguồn kiểm được (mục, trang in); Claude kiểm mẫu ≥ 20% số dòng với sách thật.
- [ ] Không có khóa, `.env`, sách/slide đầy đủ trong diff.

Đạt → merge vào nhánh US (`SDD-TDD.md` 9.3). Không đạt → ghi lý do cụ thể vào mục "Review" của brief, trả lại (tối đa 2 vòng).

## Task thường giao
| Loại | Ví dụ | Kiểm bằng |
|---|---|---|
| E2E đỏ từ spec đã duyệt | `/e2e-from-spec` cho US-02, US-06, US-08 | Playwright mock đỏ đúng lý do |
| Trang giao diện theo spec | Trang Đối chiếu, Kiểm tra lệch, Kết quả | e2e mock xanh + `/design-guard` |
| Nháp dữ liệu gold | `eval/gold/qa.csv`, `align.csv`, nháp khẳng định lệch | Claude kiểm mẫu với sách |
| Gán nhãn độc lập / rà chéo | 15 slide chung để tính κ | Claude tính κ, người dùng phân xử |
