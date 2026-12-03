# Plan — US-00

## Hợp đồng API
```yaml
paths:
  /health:
    get:
      responses:
        "200": { content: { application/json: { example: { status: UP, db: UP } } } }
        "503": { content: { application/json: { example: { status: DOWN, db: DOWN } } } }
```
Lỗi chung của mọi API: `{ "code": "<MÃ>", "message": "<tiếng Việt>" }`.

## Dữ liệu
- `backend/src/main/resources/db/migration/V1__init.sql` — course, document, job, section, chunk; `CREATE EXTENSION vector`; HNSW (`vector_cosine_ops`) trên `chunk.embedding vector(768)`; GIN trên `chunk.tsv`.
- Chiều embedding 768 (`outputDimensionality` của `gemini-embedding-001`) vì HNSW của pgvector giới hạn 2000 chiều.

## Backend
- Maven, Java 21, Spring Boot 3.5.16, package gốc `vn.ontap`, chia theo tính năng: `common`, `health`, `course`, `document`, `ingest`, `job`, `qa`, `ai`.
- `ai/AiConfig`: `app.ai.provider=gemini` → `GoogleAiGeminiChatModel` + `GoogleAiEmbeddingModel` (LangChain4j 1.24.1), tên mô hình từ `GEMINI_CHAT_MODEL`/`GEMINI_EMBEDDING_MODEL`, `maxRetries`, timeout, log token qua `ChatModelListener`. Thiếu khóa → bean `UnconfiguredAiModels` ném `AiNotConfiguredException`.
- Test: `app.ai.provider=fake` + `FakeChatModel`/`FakeEmbeddingModel` trong `src/test/java/vn/ontap/support`.

## Frontend
- Next.js 16 App Router, Tailwind v4, `app/styles/tokens.css` (sinh từ DESIGN.md), `app/styles/ui.css` (lớp thành phần viết tay theo DESIGN.md v2), font Fontsource tự host.
- Rewrites `/api/*` → `BACKEND_URL`.

## Hạ tầng
- `docker-compose.yml`: `postgres` (pgvector/pgvector:pg16), `backend` (port 8080), `frontend` (port 3000); volume `pgdata`, `uploads`.
- `.env.example`, `Makefile` (up/test/e2e/deploy/seed/dump), `scripts/seed.sh`.
- `.github/workflows/ci.yml`.

## Test
| Scenario | Loại test | File test |
|---|---|---|
| S-00-2 | contract (Testcontainers) | `backend/src/test/java/vn/ontap/MigrationTest.java` |
| S-00-3, S-00-X | contract | `backend/src/test/java/vn/ontap/health/HealthControllerTest.java` |
| S-00-6, S-00-X | unit | `backend/src/test/java/vn/ontap/ai/AiConfigTest.java` |
| S-00-1 | kiểm trên bản deploy | `ACCEPTANCE.md` mục 1 |
| S-00-4, S-00-5 | kiểm tay / CI | `ACCEPTANCE.md` |

## Rủi ro
- Testcontainers cần Docker trên máy dev và CI (ubuntu-latest có sẵn).
