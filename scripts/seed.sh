#!/usr/bin/env bash
# make seed — tạo môn demo, tải giáo trình, chờ xử lý xong, in thời gian thật (R-01-6).
# Dùng: SEED_PDF=/đường/dẫn/goodrich.pdf API=http://localhost:8080 ./scripts/seed.sh
set -euo pipefail
API="${API:-http://localhost:8080}"
PDF="${SEED_PDF:-backend/src/test/resources/fixtures/sample-goodrich-like.pdf}"
NAME="${SEED_COURSE:-CTDL&GT Java}"

[ -f "$PDF" ] || { echo "Không thấy tệp $PDF (đặt SEED_PDF)"; exit 1; }
num() { grep -oE "\"$1\"[[:space:]]*:[[:space:]]*[0-9]+" | head -1 | grep -oE '[0-9]+$'; }
str() { grep -oE "\"$1\"[[:space:]]*:[[:space:]]*\"[^\"]*\"" | head -1 | sed -E 's/.*:[[:space:]]*"(.*)"/\1/'; }

course=$(curl -sf -X POST "$API/api/courses" -H 'content-type: application/json' -d "{\"name\":\"$NAME\"}" | num id)
echo "Môn: $NAME (id=$course)"
start=$(date +%s)
up=$(curl -sf -X POST "$API/api/courses/$course/documents" -F "file=@$PDF;type=application/pdf" -F role=MAIN)
job=$(echo "$up" | num jobId)
doc=$(echo "$up" | num documentId)
echo "Tài liệu id=$doc, job id=$job — đang xử lý…"
while true; do
  j=$(curl -sf "$API/api/jobs/$job")
  status=$(echo "$j" | str status); progress=$(echo "$j" | num progress)
  printf '\r  %s %s%%   ' "$status" "$progress"
  case "$status" in
    DONE) break ;;
    FAILED) echo; echo "Lỗi: $(echo "$j" | str error)"; exit 1 ;;
  esac
  sleep 2
done
end=$(date +%s)
pages=$(curl -sf "$API/api/courses/$course" | num pageCount)
echo; echo "Xong: $pages trang trong $((end - start)) giây (ghi số này vào README mục 'Số đo')."
