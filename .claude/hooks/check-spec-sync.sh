#!/usr/bin/env bash
# Stop hook: chặn kết thúc lượt nếu code sản phẩm thay đổi mà không có thay đổi test hoặc spec tương ứng.
# Exit 0 = cho dừng; exit 2 = chặn, stderr được gửi lại cho Claude.
input="$(cat)"
# Tránh vòng lặp vô hạn: nếu Claude đang tiếp tục vì chính hook này thì cho dừng.
if echo "$input" | grep -Eq '"stop_hook_active"[[:space:]]*:[[:space:]]*true'; then exit 0; fi
git rev-parse --is-inside-work-tree >/dev/null 2>&1 || exit 0

changed="$( { git diff --name-only HEAD 2>/dev/null; git ls-files --others --exclude-standard 2>/dev/null; } | sort -u )"
[ -z "$changed" ] && exit 0

prod="$(echo "$changed" | grep -E '^(backend/src/main/|frontend/(app|src|components|lib)/)' | grep -Ev '\.(test|spec)\.(ts|tsx)$' || true)"
[ -z "$prod" ] && exit 0

tests="$(echo "$changed" | grep -E '^(backend/src/test/|frontend/e2e/)|\.(test|spec)\.(ts|tsx)$' || true)"
specs="$(echo "$changed" | grep -E '^specs/' || true)"

if [ -z "$tests" ] && [ -z "$specs" ]; then
  {
    echo "SDD/TDD: Có thay đổi code sản phẩm nhưng không có thay đổi test hoặc spec:"
    echo "$prod" | sed 's/^/  - /'
    echo "Hãy viết/cập nhật test cho Scenario ID tương ứng (/tdd-cycle) hoặc cập nhật specs/US-xx (/sdd-spec) trước khi kết thúc."
    echo "Nếu đây chỉ là refactor không đổi hành vi, ghi rõ điều đó và chạy toàn bộ test để chứng minh."
  } >&2
  exit 2
fi
exit 0
