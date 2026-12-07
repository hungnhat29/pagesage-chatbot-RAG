"""US-25 S-25-19 — chuẩn bị môn bản sao "thiếu vector" để đo hỏi đáp khi chỉ mục chưa xong.

prepare(): tải lại đúng PDF của môn gốc vào môn "eval-novec-<0|30>" (trúng cache cấp file của US-24 → 0 lời gọi
embedding), rồi qua psql trong container postgres: bỏ vector của các đoạn ngoài 30 % đầu theo thứ tự ưu tiên R-25-4
(`none` = bỏ hết), tài liệu PARTIAL, job PAUSED tới 2099 để worker không lấp lại.
Chỉ dùng thư viện chuẩn + Docker Compose của dự án.
"""
import json
import math
import pathlib
import re
import subprocess
import sys
import uuid

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import eval_align as ea  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
EvalError = ea.EvalError
MODES = {"none": ("qa_no_vector", 0), "30": ("qa_partial_30", 30)}


def threshold_key(mode):
    if mode not in MODES:
        raise EvalError(f"--vector-mode phải là none hoặc 30, nhận '{mode}'")
    return MODES[mode][0]


def load_thresholds(path, mode):
    """Đọc khối ngưỡng của chế độ (YAML phẳng 2 cấp); thiếu khóa hoặc chưa khóa ngưỡng → dừng trước khi gọi API."""
    key = threshold_key(mode)
    text = pathlib.Path(path).read_text(encoding="utf-8")
    if not re.search(r'^locked_on:\s*"?\d{4}-\d{2}-\d{2}', text, re.M):
        raise EvalError("Ngưỡng chưa khóa trong eval/thresholds.yaml — khóa trước khi chạy.")
    out, inside = {}, False
    for line in text.splitlines():
        if re.match(rf"^{key}:", line):
            inside = True
            continue
        if inside and re.match(r"^\S", line):
            break
        m = re.match(r"^\s+(\w+):\s*([^#\n]+)", line) if inside else None
        if m:
            v = m.group(2).strip().strip('"')
            out[m.group(1)] = float(v) if re.fullmatch(r"\d+(\.\d+)?", v) else v
    if not out:
        raise EvalError(f"Thiếu khóa ngưỡng '{key}' trong {path} — ghi ngưỡng (commit riêng) TRƯỚC khi chạy.")
    return out


def select_kept(chunks, pct):
    """Giữ ceil(pct·N/100) đoạn đủ điều kiện đầu tiên theo (embed_priority giảm dần, ord) — đúng thứ tự embed của R-25-4."""
    eligible = [c for c in chunks if c["embed_status"] != "SKIPPED"]
    eligible.sort(key=lambda c: (-int(c["embed_priority"]), int(c["ord"])))
    return [c["id"] for c in eligible[:math.ceil(pct * len(eligible) / 100)]]


def reset_sql(document_id, kept_ids):
    doc = int(document_id)
    kept = ",".join(str(int(i)) for i in kept_ids)
    return (
        f"update chunk set embedding = null, embed_status = 'PENDING', embed_model = null, embed_lease_until = null "
        f"where document_id = {doc} and embed_status <> 'SKIPPED' and not (id = any(array[{kept}]::bigint[]));\n"
        f"update document set status = 'PARTIAL' where id = {doc};\n"
        f"update job set status = 'PAUSED', wait_reason = 'DAILY_QUOTA', resume_at = '2099-01-01' "
        f"where id = (select max(id) from job where document_id = {doc});"
    )


def _fraction(v):
    n, d = str(v).split("/")
    return int(n), int(d)


def compare(auto, th):
    """So chỉ số tự động với ngưỡng; độ đúng cần chấm tay (US-19) nên là PENDING."""
    cp = auto.get("citation_precision")
    fr_max, _ = _fraction(th["false_refusal_max"])
    ab_min, _ = _fraction(th["abstain_min"])
    return {
        "citation_precision": {"value": cp, "min": th["citation_precision_min"],
                               "verdict": "PASS" if cp is not None and cp >= th["citation_precision_min"] else "FAIL"},
        "false_refusal": {"value": f"{auto['false_refusal']}/{auto['answerable_total']}", "max": th["false_refusal_max"],
                          "verdict": "PASS" if auto["false_refusal"] <= fr_max else "FAIL"},
        "abstain": {"value": f"{auto['abstain_correct']}/{auto['abstain_total']}", "min": th["abstain_min"],
                    "verdict": "PASS" if auto["abstain_correct"] >= ab_min else "FAIL", "indicator": True},
        "correct": {"value": None, "min": th.get("correct_min"), "verdict": "PENDING"},
    }


# ---------------- Docker / API ----------------

def psql(sql):
    r = subprocess.run(["docker", "compose", "exec", "-T", "postgres", "psql", "-U", "app", "-d", "app", "-At", "-F", "\t",
                        "-v", "ON_ERROR_STOP=1", "-c", sql], capture_output=True, text=True, encoding="utf-8", cwd=ROOT)
    if r.returncode != 0:
        raise EvalError(f"psql lỗi: {r.stderr.strip()}")
    return [line.split("\t") for line in r.stdout.splitlines() if line]


def pdf_from_container(document_id):
    rows = psql(f"select storage_path from document where id = {int(document_id)}")
    if not rows or not rows[0][0]:
        raise EvalError("Không tìm thấy tệp PDF của giáo trình gốc — truyền --pdf.")
    r = subprocess.run(["docker", "compose", "exec", "-T", "backend", "cat", rows[0][0]], capture_output=True, cwd=ROOT)
    if r.returncode != 0 or not r.stdout.startswith(b"%PDF"):
        raise EvalError("Không đọc được PDF trong container backend — truyền --pdf.")
    return r.stdout


def _upload_main(base, course, name, data):
    boundary = uuid.uuid4().hex
    parts = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"role\"\r\n\r\nMAIN\r\n"
             f"--{boundary}\r\nContent-Disposition: form-data; name=\"replace\"\r\n\r\nfalse\r\n"
             f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{name}\"\r\n"
             f"Content-Type: application/pdf\r\n\r\n").encode("utf-8") + data + f"\r\n--{boundary}--\r\n".encode()
    return ea._req(base, "POST", f"/api/courses/{course}/documents", parts,
                   {"content-type": f"multipart/form-data; boundary={boundary}"})


def find_prepared(courses, pct):
    """Môn bản sao "eval-novec-<pct>" đã chuẩn bị xong (giáo trình PARTIAL) → (id môn, id tài liệu) để chạy tiếp."""
    for c in courses:
        doc = c.get("mainDocument") or {}
        if c.get("name") == f"eval-novec-{pct}" and doc.get("status") == "PARTIAL":
            return c["id"], doc["id"]
    return None


def prepare(base, course, mode, pdf_path=None):
    """Tạo môn bản sao thiếu vector (hoặc dùng lại bản đã chuẩn bị); trả (id môn, thông tin chuẩn bị)."""
    _, pct = MODES[mode]
    found = find_prepared(ea._req(base, "GET", "/api/courses"), pct)
    if found:
        print(f"dùng lại môn bản sao {found[0]} (tài liệu {found[1]})")
        return found[0], {"source_course": course, "document": found[1], "reused": True}
    src = ea._req(base, "GET", f"/api/courses/{course}").get("mainDocument")
    if not src:
        raise EvalError(f"Môn {course} chưa có giáo trình CHÍNH.")
    data = pathlib.Path(pdf_path).read_bytes() if pdf_path else pdf_from_container(src["id"])
    created = ea._req(base, "POST", "/api/courses", json.dumps({"name": f"eval-novec-{pct}"}).encode("utf-8"),
                      {"content-type": "application/json"})
    up = _upload_main(base, created["id"], src["filename"], data)
    ea._wait_job(base, up["jobId"], "nạp lại PDF (cache cấp file)")
    doc = up["documentId"]
    chunks = [{"id": int(r[0]), "ord": int(r[1]), "embed_priority": int(r[2]), "embed_status": r[3]}
              for r in psql(f"select id, ord, embed_priority, embed_status from chunk where document_id = {int(doc)}")]
    kept = select_kept(chunks, pct)
    psql(reset_sql(doc, kept))
    eligible = sum(1 for c in chunks if c["embed_status"] != "SKIPPED")
    info = {"source_course": course, "document": doc, "eligible": eligible, "kept_vectors": len(kept)}
    print(f"môn bản sao {created['id']} (tài liệu {doc}): giữ vector {len(kept)}/{eligible} đoạn")
    return created["id"], info
