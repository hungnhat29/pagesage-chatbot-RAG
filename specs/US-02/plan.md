# Plan — US-02

## Hợp đồng API
```yaml
# OpenAPI rút gọn
paths:
  /api/...:
    post:
      requestBody: {}
      responses:
        "201": {}
        "400": { description: "<mã lỗi + thông điệp tiếng Việt>" }
```

## Dữ liệu
- Migration: `V<n>__<mô_tả>.sql` — bảng/cột/index thay đổi.

## Backend
- Lớp / service / AiService (record kết quả), prompt `prompts/<tên>.md`.

## Frontend
- Trang / component, `data-testid`, token DESIGN.md dùng, link frame Figma (nếu có).

## Test
| Scenario | Loại test | File test |
|---|---|---|
| S-xx-1 | contract | `backend/src/test/.../XxxControllerTest.java` |

## Rủi ro
- …
