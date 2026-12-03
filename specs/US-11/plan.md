# Plan — US-11 (bản tối giản S1)

## Hợp đồng API
```yaml
components:
  schemas:
    Citation: { chunkId: integer, section: string, page: integer, role: MAIN|SECONDARY, label: string }  # label "[6.1, tr. 226]"
paths:
  /api/courses/{id}/qa:
    post:
      requestBody: { question: string (1..1000) }
      responses:
        "200": { answer: string, citations: [Citation] }
        "400": Error(EMPTY_QUESTION|QUESTION_TOO_LONG)
        "404": Error(COURSE_NOT_FOUND)
        "409": Error(NO_DOCUMENT)
        "429": Error(QUOTA_EXCEEDED)
        "502": Error(AI_ERROR)
        "503": Error(AI_NOT_CONFIGURED)
  /api/chunks/{id}:
    get:
      responses:
        "200": { id, text, section, sectionTitle, page, role }
        "404": Error(CHUNK_NOT_FOUND)
```

## Dữ liệu
- Không có migration mới (dùng `chunk.embedding`, `section` từ V1).

## Backend
- `qa/QaController`, `QaService`: kiểm câu hỏi → kiểm môn có MAIN READY → embedding câu hỏi → `ChunkSearchRepository.topKByVector(documentId, vec, 5)` (`ORDER BY embedding <=> ?`) → rỗng thì trả câu từ chối không gọi mô hình → `QaAssistant` (AiService) → lọc `chunkIds` ⊂ đoạn đã tìm → thay `[#id]` bằng `[mục, tr. trang]` từ DB.
- `qa/QaAssistant` (LangChain4j AiService): `AnswerWithCitations answer(@V("question"), @V("context"))`, record `AnswerWithCitations(String answer, List<Long> chunkIds)`.
- Prompt `backend/src/main/resources/prompts/qa-system.md`, `qa-answer.md` (dòng đầu `<!-- prompt: qa-answer v1 -->`).
- `ai/AiErrorMapper`: `RateLimitException` → `QuotaExceededException` (429); `AiNotConfiguredException` (503); khác → 502.
- `chunk/ChunkController` `GET /api/chunks/{id}`.

## Frontend
- `app/courses/[id]/qa/page.tsx` — cột hội thoại + cột nguồn (DESIGN.md v2, artboard QA): ô "Câu hỏi của bạn" (textarea), nút "Hỏi" (button-primary, duy nhất trên màn), `qa-answer` (chat-bubble-assistant), `chat-bubble-user`, `citation-chip` (chip-citation), `citation-drawer` (`--shadow-float`, `--ease-enter`), cột phải "Nguồn của câu trả lời" (`source-row`, nút "Mở đoạn gốc") có `badge-main` "CHÍNH", `qa-loading`, `qa-error`, `qa-empty`, `qa-no-citation`.

## Test
| Scenario | Loại test | File test |
|---|---|---|
| S-11-1,2,3, E, X, B | contract (Testcontainers + FakeChatModel/FakeEmbeddingModel) | `backend/src/test/java/vn/ontap/qa/QaContractTest.java` |
| S-11-4 | contract | `backend/src/test/java/vn/ontap/qa/ChunkContractTest.java` |
| S-11-1,4, E, L, X, B (UI) | e2e mock | `frontend/e2e/US-11.spec.ts` |
| S-11-5 | e2e live `@live` | `frontend/e2e/US-11.spec.ts` |

## Rủi ro
- Gemini trả JSON không đúng schema → AiService ném lỗi → 502 AI_ERROR (đo tần suất ở eval).
- Free tier hạn mức thấp: dùng khóa trả phí ngày nghiệm thu.
