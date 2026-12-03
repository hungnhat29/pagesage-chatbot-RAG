# Biên bản nghiệm thu — Sprint S1

- Ngày: 2026-12-01 (lần 1), 2026-12-03 (lần 3, có khóa Gemini) · Bản deploy: máy dev `http://localhost:3000` (Docker Compose; chưa có máy demo) · Tag: _chưa gắn — thư mục chưa là git repo_ · Commit: _không có_
- Người làm: Claude Code (theo lệnh chủ dự án) · Người nghiệm thu: _chưa có — cần một thành viên khác người làm_
- Phạm vi: US-00, US-01, US-11 (bản tối giản). Spec: US-00 v2, US-01 v5, US-11 v3 — `approved` theo ủy quyền trong lệnh chủ dự án, **cần người duyệt thứ hai xác nhận** (`.dev-memory/QUESTIONS.md` Q-3).

## 1. Kiểm tra kỹ thuật
| Hạng mục | Kết quả | Bằng chứng |
|---|---|---|
| `docker compose up` (postgres pgvector, backend, frontend), `/health` 200 | **Đạt** (máy dev) | `{"db":"UP","status":"UP"}` cả ở `:8080/health` và qua proxy `:3000/health`; `GET :3000/` 200 có "Thư viện môn học" |
| `seed.bat` tạo môn demo với sách thật (thời gian xử lý thật) | **Đạt** (lần 3) | 738 trang, 329 mục, 864/864 đoạn có embedding, **1.032 giây (~17,2 phút)**, 0 lần phải chờ 429 |
| Test backend (unit + contract, Testcontainers pgvector, Fake models, sách thật) | **xanh 65/65** | `test-all.bat` (lần 3); lần 2: 55, lần 1: 50 |
| Test frontend Vitest | **xanh 12/12** | `npx vitest run` → `Tests 12 passed` |
| Lint + typecheck + build frontend | **Đạt** | `eslint .` exit 0, `tsc --noEmit` exit 0, `next build` thành công |
| E2E `mock` (Playwright) | **xanh 20/20** | `npx playwright test --project=mock` → `20 passed` |
| E2E `live` của mọi sprint đến hiện tại (2 test `@live`) | **xanh 2/2** trên bản Docker local (lần 3) | `e2e-live.bat` → `2 passed (27.5s)`, Gemini thật. Chưa chạy trên server công khai (chưa có VM) |
| CI trên `main` | **Chưa kiểm** | `.github/workflows/ci.yml` đã viết; chưa có repo GitHub. Các lệnh trong CI đã chạy xanh ở máy dev |
| Soát giao diện `/design-guard` | **Không lỗi chặn** | Soát tự động: 0 hex/rgb ngoài tokens/paper.css, 0 giá trị `[...]`, 0 easing cấm, 0 font lạ, 0 `outline:none`, 0 spinner/canvas. Bằng mắt: ảnh 375/768/1440 không tràn ngang. Nên sửa: Fraunces dùng bản tĩnh 600 (chưa có trục SOFT 100); CLI `@google/design.md` không chạy trên máy này nên `tokens.css` chép từ `design/tokens.css` |

## 2. Nghiệm thu theo AC
| US | AC | Kết quả | Bằng chứng | Người kiểm |
|---|---|---|---|---|
| US-00 | R-00-1 Clone → `docker compose up` → mở web ≤ 30 phút | Đạt trên máy dev; **cần người mới đo giờ** | Mục 1; README "Chạy nhanh" | _chờ_ |
| US-00 | R-00-2 Compose PostgreSQL+pgvector, backend, frontend; Flyway | **Đạt** | `MigrationTest` (S-00-2: bảng, `vector(768)`, HNSW cosine, GIN, extension), compose up | _chờ_ |
| US-00 | R-00-3 CLAUDE.md, DESIGN.md, specs template, 7 skill, hook; mỗi TV đã chạy /sdd-spec, /tdd-cycle | **Một phần** — tệp có đủ (7 skill, 3 template, hook Stop); việc mỗi TV chạy thử: CẦN NGƯỜI KIỂM. Hook chưa có tác dụng vì chưa `git init` | `ls .claude/skills` = 7 | _chờ_ |
| US-00 | R-00-4 CI chạy JUnit+Testcontainers và lint/unit/build mỗi PR | **Chưa kiểm** (chưa có GitHub) | `.github/workflows/ci.yml` | _chờ_ |
| US-00 | R-00-5 README ghi mô hình Gemini + hạn mức AI Studio + ngày | **Đạt một phần** — mô hình + hạn mức embedding đo từ lỗi 429 thật (100 đoạn/phút, 30k token/phút, 2026-12-03); hạn mức chat chưa đọc trong AI Studio | README mục "Gemini" | _chờ_ |
| US-01 | R-01-1 PDF ≤ 100 MB; sai định dạng / quá lớn có thông báo | **Đạt** | contract `DocumentUploadContractTest` (S-01-1, S-01-2, S-01-3 biên 100 MB và 100 MB+1, tên tệp lạ); e2e S-01-2, S-01-3; deploy: tải `.docx` → "Tệp không phải PDF…" (`evidence/S1-upload-docx-error-1440.png`). Chưa thử tệp 100 MB thật qua proxy Next.js | _chờ_ |
| US-01 | R-01-2 Job nền, tiến độ trong DB, tải lại vẫn đúng, lỗi có lý do + Chạy lại | **Đạt** | contract `IngestJobContractTest` (S-01-4 tiến độ không giảm, DONE 100; S-01-5 FAILED + retry 202/409); e2e S-01-4 (reload vẫn 40%), S-01-5; deploy: `evidence/S1-course-job-failed-*.png` | _chờ_ |
| US-01 | R-01-3 Một CHÍNH mỗi môn, hỏi thay thế | **Đạt** | contract S-01-6 (409 MAIN_EXISTS, replace xóa cascade), unique index (`MigrationTest`); e2e S-01-6 (Giữ / Thay thế gửi `replace=true`) | _chờ_ |
| US-01 | R-01-4 20 mục Goodrich khớp tiêu đề + trang in ≥ 19/20 | **Đạt trên sách thật** (chạy lại lần 2) | `RealBookTest`: 20/20 mục lấy mẫu (seed cố định) từ trang Contents in của sách khớp số mục + tiêu đề + trang in; 6.1 → tr. 226. Fixture tổng hợp vẫn giữ cho CI | _chờ_ |
| US-01 | R-01-5 Sách không bookmark dùng được + cảnh báo | **Đạt** | unit S-01-9 (3 phần 10 trang + cảnh báo), `ChunkerTest` (vẫn có đoạn), contract `noBookmarkWarning`, e2e S-01-9 | _chờ_ |
| US-01 | R-01-6 Đo thời gian xử lý 738 trang, ghi README | **Đạt trên máy dev** — 1.032 s; máy demo/server chưa đo | README "Số đo"; lần 1 seed dừng 44% vì vượt 30k token/phút → thêm S-01-14 (bộ giới hạn + chờ-thử-lại) | _chờ_ |
| US-01 | R-01-7 Mục lục 3 cấp có trang in, nhãn CHÍNH | **Đạt trên sách thật** (lần 3 tài liệu READY nên mục lục hiện trên giao diện) | Lỗi tìm ra khi chạy lại: bookmark sách thật chỉ có 2 cấp → thêm S-01-13 (spec v4) bổ sung cấp 3 từ trang Contents in; `RealBookTest`: 204/204 tiểu mục nằm đúng trang PDF; DB bản deploy: 329 mục, 6.1.1 @ tr. 227. Cùng với contract `tocEndpoint`, Vitest TocTree, e2e S-01-11 | _chờ_ |
| US-11 | R-11-1 Hỏi một câu → trả lời tiếng Việt có ≥ 1 trích dẫn mục + trang **trên bản deploy** | **Đạt trên bản Docker local với sách thật** (lần 3): "Stack khác queue thế nào?" → tiếng Việt có `[6.1, tr. 226]`, `[6.2, tr. 238]`; "Stack là gì?" → `[6.1, tr. 226]`, `[6.1.1, tr. 227]`. Server công khai: chưa | contract `QaContractTest` S-11-1 ("[6.1, tr. 226]" từ metadata), S-11-2 (loại ID bịa), S-11-3 (top-5 đúng môn, prompt có phiên bản), E/X/B; e2e S-11-1, S-11-L/X/B/E | _chờ_ |
| US-11 | R-11-3 Trích dẫn bấm được, mở đúng đoạn, nhãn CHÍNH/PHỤ | **Đạt** — e2e `@live` bấm chip → ngăn đoạn gốc có "CHÍNH" (lần 3) | contract `ChunkContractTest` S-11-4; Vitest CitationChip; e2e S-11-4 | _chờ_ |
| US-11 | R-11-4 Trả lời ≤ 20 s | **Đạt** — 5,5 s và 13,6 s trên sách thật; e2e `@live` S-11-5 xanh. Lần đầu 27 s vì `gemini-3.8-flash` quá tải (503) → thêm S-11-6 (mô hình dự phòng `gemini-3.5-flash-lite`, timeout chính 12 s) | `frontend/e2e/US-11.spec.ts`, log backend | _chờ_ |
| US-11 | R-11-2 Viết lại sang tiếng Anh, tìm kết hợp | Ngoài phạm vi S1 → S2 | spec US-11 | — |

Tổng (sau lần 3, 2026-12-03): 15 AC thuộc S1. **Đạt 11** (R-00-2, R-01-1…R-01-7, R-11-1, R-11-3, R-11-4 — trên bản Docker local với sách thật và Gemini thật), **một phần/chờ người 3** (R-00-1, R-00-3, R-00-5), **chưa kiểm 1** (R-00-4 CI — chưa có GitHub). Còn mở: chạy lại trên server công khai (chờ VM Google Cloud).

## 2b. Chạy lại lần 2 (2026-12-01) với tài liệu demo trong `docs/demo/`
Tài liệu: giáo trình CHÍNH `Data Structures and Algorithms in Java, 6th Edition.pdf` (738 trang, 10 MB); tài liệu PHỤ `1_CSD201.zip` (10 slide `.ppt`). Mô hình chuyển sang `gemini-3.8-flash` (free tier, Stable), embedding `gemini-embedding-001`.

| Chốt chặn | Kết quả lần 2 | Bằng chứng |
|---|---|---|
| R-01-4 trên sách thật (Q-1) | **Đạt** — 20/20 | `RealBookTest` |
| R-01-7 mục lục 3 cấp trên sách thật | **Lỗi → đã sửa → Đạt** (parser, DB) | Bookmark chỉ có 2 cấp (22 + 103, 0 tiểu mục). Sửa theo TDD: spec v4 S-01-13 → test đỏ → `PrintedTocParser` → xanh; 329 mục, 204 tiểu mục, 100% nằm đúng trang |
| Tải sách 10 MB qua proxy Next.js trên deploy | **Đạt** | `seed.bat`: tải lên, đọc 738 trang, chia đoạn trong container |
| `make seed` / R-01-6 thời gian tới DONE | **Chưa đạt** — job dừng ở 40%: "Chưa cấu hình khóa Gemini…" | `seed.bat`; `.env` vẫn chưa có `GEMINI_API_KEY` lúc chạy |
| R-11-1, R-11-3, R-11-4, e2e `@live` | **Chưa chạy** — cùng lý do | `e2e-live.bat` đã sẵn, dùng sách thật qua `LIVE_PDF` |
| Slide `.ppt` (nguồn PHỤ) | **Không thuộc S1** — tải slide là US-02 (S2); S1 chỉ nhận `role=MAIN`. Ghi nhận cho S2: cả 10 tệp là định dạng `.ppt` cũ (OLE2) → cần Apache POI HSLF | `unzip -l docs/demo/1_CSD201.zip` |
| Toàn bộ test | **Xanh**: backend 55/55, Vitest 12/12, Playwright mock 20/20, lint, typecheck | `test-all.bat` exit 0 |

## 2c. Chạy lại lần 3 (2026-12-03) — có khóa Gemini free tier
| Chốt chặn | Kết quả | Bằng chứng |
|---|---|---|
| Khóa Gemini | Có (AI Studio, free tier) | backend log: `gemini-3.8-flash` / `gemini-embedding-001` |
| Seed sách thật lần đầu | **Lỗi → sửa → Đạt**: dừng 44% vì vượt 30k token/phút → spec US-01 v5 S-01-14 → test đỏ → `EmbeddingRateLimiter` + chờ-thử-lại 429 → xanh | seed lần 2: DONE 1.032 s, 864/864 đoạn |
| Hỏi đáp thật | **Lỗi → sửa → Đạt**: `gemini-3.8-flash` trả 503 "high demand" liên tục (gọi thẳng REST cũng 503) → spec US-11 v3 S-11-6 → test đỏ → mô hình dự phòng `gemini-3.5-flash-lite` → xanh; 5,5 s / 13,6 s | log: "chuyển sang mô hình dự phòng" |
| E2E `@live` | **2/2 xanh** | `e2e-live.bat` (fixture nhỏ để tiết kiệm hạn mức) |
| Toàn bộ test | **Xanh**: backend 65, Vitest 12, mock 20, lint, typecheck | `test-all.bat` exit 0 |
| Server công khai | **Chưa** — Oracle lỗi đăng ký; đang tạo VM Google Cloud (trial 300 USD) | `deploy/deploy.sh` sẵn sàng |

## 3. Số liệu (eval)
S1 không có eval (eval hỏi đáp thuộc US-19, S3). `eval/thresholds.yaml` không bị đụng.

## 4. Bị cắt / tồn đọng
| Hạng mục | Lý do | Chuyển sang |
|---|---|---|
| Chạy seed sách Goodrich + e2e `@live` + đo R-01-6, R-11-4 | Thiếu `GEMINI_API_KEY` và sách thật trên máy này | Làm ngay khi có khóa (đầu S2, trước task mới) |
| Hạn mức AI Studio + thử 2 mô hình × 10 câu (T-07) | Cần tài khoản giữ khóa | Đầu S2 |
| Thay fixture 20 mục tổng hợp bằng 20 mục trích từ sách thật | Không có sách trong repo (đúng luật) | Đầu S2 (Q-1) |
| CI trên GitHub, nhánh main bảo vệ, tag v0.1 | Thư mục chưa là git repo | Khi nhóm tạo repo |
| Vạch cắt IMPL_PLAN mục 7 | **Không phải dùng**: cảnh báo không bookmark và chip trích dẫn bấm được đều đã làm | — |

## 5. Kết luận
- [ ] Đạt — bản deploy được chấp nhận
- [ ] Đạt có điều kiện — (liệt kê)
- [ ] Chưa đạt

Đề xuất của người làm (người nghiệm thu quyết, cập nhật 2026-12-03): **Đạt có điều kiện** — 11/15 AC đạt với sách thật + Gemini thật trên bản Docker local; điều kiện: (1) deploy lên server công khai và chạy lại `@live` ở đó; (2) người duyệt thứ hai xác nhận spec (đã có thêm US-01 v4–v5, US-11 v3); (3) ghi hạn mức chat trong AI Studio vào README; (4) có repo GitHub để CI chạy.

## Cách tự kiểm
```bash
cp .env.example .env            # điền GEMINI_API_KEY
docker compose up -d --build
make seed SEED_PDF=/đường/dẫn/goodrich.pdf
cd frontend && BASE_URL=http://localhost:3000 npx playwright test --project=live
```
Bằng chứng ảnh: `docs/sprints/sprint-1/evidence/` (thư viện 375/768/1440, trang môn có job lỗi + Chạy lại, hỏi đáp khi chưa có giáo trình, lỗi tải .docx).
