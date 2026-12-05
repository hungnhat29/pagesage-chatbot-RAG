# Plan — US-12 (+ R-11-2)

## Hợp đồng API (không đổi đường dẫn)
```yaml
POST /api/courses/{id}/qa: { question }
  200: { answer, citations: [{ chunkId, section, page, role: MAIN|SECONDARY, label }] }
  # CHÍNH: section = số mục, page = trang in, label "[6.1, tr. 226]"
  # PHỤ:   section = tên bộ slide không đuôi, page = số slide, label "[2A-Stacks, slide 5]"
GET /api/chunks/{id}:
  200: { id, text, section, sectionTitle, page, role }   # đoạn slide: sectionTitle = tiêu đề slide
```

## Backend
- `ai/AiConfig`: bean `rewriteChatModel` (dự phòng nếu có, ngược lại mô hình chính cùng cấu hình); test: `FakeChatModel` thứ ba, mặc định trả "" (→ dùng câu gốc).
- `qa/QueryRewriter` (AiService trả `String`), `resources/prompts/qa-rewrite.md` (v1).
- `align/SearchRepository`: thêm `vectorTopK(List<Long> docIds, float[] q, k)` (trả id + cosine) và `keywordTopK(List<Long> docIds, String text, k)` (id) — không join `section` để dùng được cho đoạn slide.
- `qa/Rrf.fuse(lists, k, limit)` — RRF theo đoạn.
- `qa/QaService`: luồng mục "Cách xử lý"; `app.qa.min-similarity` (mặc định hiệu chỉnh), `app.qa.secondary-k=2`.
- `qa/ChunkRepository`: `left join section` + `left join slide_unit`; `ChunkMeta.label()` theo vai trò; `findByIds`.
- Prompt `qa-system.md` v2 (quy tắc PHỤ nói khác), `qa-answer.md` v2.
- `resolve`: hậu kiểm theo câu (S-12-3, S-12-B), chuẩn hóa từ chối (S-12-6).

## Frontend
- `lib/api.ts`: lỗi mạng → `NETWORK_ERROR` "Không kết nối được máy chủ. Bạn kiểm tra mạng rồi thử lại." (trang tải lỗi vẫn dùng câu chung qua `loadErrorMessage`).
- `CitationDrawer`: đoạn PHỤ hiện "slide <n>" thay "tr. <n>".
- Trang Hỏi đáp: cột nguồn hiện `badge-secondary` "PHỤ" + "2A-Stacks · slide 5", nút "Mở slide".

## Test
| Scenario | Loại | File |
|---|---|---|
| S-12-1..6, B | contract | `backend/.../qa/TrustedQaContractTest.java` |
| S-12-3, B | unit | `backend/.../qa/AnswerPostCheckTest.java` |
| S-12-4, S-12-6, S-12-7 | e2e mock | `frontend/e2e/US-12.spec.ts` |
| R-11-2, R-12-1 | kiểm thật | `eval/manual/qa-s2-20.csv` + `eval/results/qa-s2/` |
