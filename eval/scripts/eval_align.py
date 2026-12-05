"""US-17 — đo độ chính xác đối chiếu slide → mục sách trên eval/gold/align.csv, qua đúng API của web.

Chạy:  python -I eval/scripts/eval_align.py --base http://localhost:8080 --course 5 [--zip docs/demo/1_CSD201.zip]
Ghi:   eval/results/align/<YYYY-MM-DD>_<commit>.json + .md
Định nghĩa chỉ số: specs/US-17/spec.md (chốt trước khi chạy split=test). Chỉ thư viện chuẩn.
"""
import argparse
import csv
import datetime as dt
import json
import pathlib
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
import uuid
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
GOLD_COLUMNS = ["slide_id", "deck", "slide_number", "slide_title", "gold_section", "gold_section_title",
                "gold_printed_page", "in_kappa_subset", "alt_sections", "split", "notes"]
NIB = "NOT_IN_BOOK"


class EvalError(Exception):
    """Lỗi làm dừng phép đo (không ghi kết quả dở)."""


# ---------------- dữ liệu ----------------

def load_gold(path):
    path = pathlib.Path(path)
    if not path.exists():
        raise EvalError(f"Không đọc được gold: {path}")
    with open(path, encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    if not rows:
        raise EvalError(f"Gold rỗng: {path}")
    return rows


def parse_thresholds(path):
    """Đọc thresholds.yaml (YAML phẳng 2 cấp) → các khóa của khối align; dừng nếu chưa khóa (S-17-4)."""
    text = pathlib.Path(path).read_text(encoding="utf-8")
    locked = re.search(r'^locked_on:\s*"?([^"\n]*)"?', text, re.M)
    if not locked or not re.match(r"\d{4}-\d{2}-\d{2}$", locked.group(1).strip()):
        raise EvalError("Ngưỡng chưa khóa trong eval/thresholds.yaml — khóa trước khi chạy.")
    out, inside = {}, False
    for line in text.splitlines():
        if re.match(r"^align:", line):
            inside = True
            continue
        if inside and re.match(r"^\S", line):
            break
        m = re.match(r"^\s+(\w+):\s*([^#\n]+)", line) if inside else None
        if m:
            v = m.group(2).strip().strip('"')
            try:
                out[m.group(1)] = float(v) if "." in v or v.isdigit() else v
            except ValueError:
                out[m.group(1)] = v
    out["locked_on"] = locked.group(1).strip()
    return out


# ---------------- chỉ số ----------------

def _truth(row):
    return {row["gold_section"]} | {a.strip() for a in row.get("alt_sections", "").split(";") if a.strip()}


def _is_desc(sec, truths):
    return any(sec == t or sec.startswith(t + ".") for t in truths)


def score_one(row, pred):
    """→ (hit1, hit3, rr, hit3_lenient)."""
    if pred is None:
        return 0, 0, 0.0, 0
    if row["gold_section"] == NIB:
        ok = 1 if pred.get("label") == NIB else 0
        return ok, ok, float(ok), ok
    if pred.get("label") == NIB or not pred.get("content", True):
        return 0, 0, 0.0, 0
    truths = _truth(row)
    top = [s for s in (pred.get("suggestions") or [])[:3]]
    rank = next((i + 1 for i, s in enumerate(top) if s in truths), None)
    lenient = 1 if any(s and _is_desc(s, truths) for s in top) else 0
    if rank is None:
        return 0, 0, 0.0, lenient
    return int(rank == 1), 1, 1.0 / rank, max(lenient, 1)


def metrics(rows, preds):
    n = len(rows)
    h1 = h3 = rr = h3l = 0
    tp = fp = fn = 0
    for row, pred in zip(rows, preds):
        a, b, c, d = score_one(row, pred)
        h1 += a; h3 += b; rr += c; h3l += d
        gold_nib = row["gold_section"] == NIB
        pred_nib = pred is not None and pred.get("label") == NIB
        tp += gold_nib and pred_nib
        fp += (not gold_nib) and pred_nib
        fn += gold_nib and not pred_nib
    return {"n": n, "hit1": h1 / n if n else 0, "hit3": h3 / n if n else 0, "mrr": rr / n if n else 0,
            "hit3_lenient": h3l / n if n else 0, "missing": sum(p is None for p in preds),
            "nib_precision": tp / (tp + fp) if tp + fp else None, "nib_recall": tp / (tp + fn) if tp + fn else None}


def kappa(a, b):
    """Cohen's κ cho hai danh sách nhãn cùng độ dài; None nếu rỗng."""
    if not a or len(a) != len(b):
        return None
    n = len(a)
    po = sum(x == y for x, y in zip(a, b)) / n
    labels = set(a) | set(b)
    pe = sum((a.count(k) / n) * (b.count(k) / n) for k in labels)
    return 1.0 if pe == 1 else (po - pe) / (1 - pe)


# ---------------- API ----------------

def _req(base, method, path, body=None, headers=None):
    req = urllib.request.Request(base + path, method=method, data=body, headers=headers or {})
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            return json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raise EvalError(f"{method} {path} → {e.code}: {e.read().decode('utf-8', 'replace')}") from e
    except urllib.error.URLError as e:
        raise EvalError(f"Không kết nối được {base}: {e.reason}") from e


def _upload(base, course, name, data):
    boundary = uuid.uuid4().hex
    parts = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"role\"\r\n\r\nSECONDARY\r\n"
             f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{name}\"\r\n"
             f"Content-Type: application/octet-stream\r\n\r\n").encode("utf-8") + data + f"\r\n--{boundary}--\r\n".encode()
    return _req(base, "POST", f"/api/courses/{course}/documents", parts,
                {"content-type": f"multipart/form-data; boundary={boundary}"})


def _wait_job(base, job_id, label):
    for _ in range(600):
        j = _req(base, "GET", f"/api/jobs/{job_id}")
        if j["status"] == "DONE":
            return
        if j["status"] == "FAILED":
            raise EvalError(f"{label}: job {job_id} lỗi: {j.get('error')}")
        print(f"  {label}… {j['progress']}%", end="\r")
        time.sleep(2)
    raise EvalError(f"{label}: quá thời gian chờ job {job_id}")


def ensure_decks(base, course, decks, zip_path):
    c = _req(base, "GET", f"/api/courses/{course}")
    main = c.get("mainDocument")
    if not main or main["status"] != "READY":
        raise EvalError(f"Môn {course} chưa có giáo trình CHÍNH READY")
    have = {d["filename"]: d for d in c.get("secondaryDocuments", []) if d["status"] == "READY"}
    for deck in decks:
        if deck in have:
            continue
        if not zip_path:
            raise EvalError(f"Môn {course} thiếu bộ slide {deck} và không có --zip để tải lên")
        with zipfile.ZipFile(zip_path) as z:
            data = z.read(deck)
        up = _upload(base, course, deck, data)
        _wait_job(base, up["jobId"], f"Đang đọc {deck}")
        print(f"  đã tải {deck} (document {up['documentId']})")
    c = _req(base, "GET", f"/api/courses/{course}")
    return main, {d["filename"]: d for d in c["secondaryDocuments"] if d["status"] == "READY"}


def run_alignment(base, doc_id, deck, mode):
    _req(base, "POST", f"/api/documents/{doc_id}/alignments?mode={mode}")
    for _ in range(600):
        r = _req(base, "GET", f"/api/documents/{doc_id}/alignments?mode={mode}")
        if r["status"] == "DONE":
            print(f"  {deck} [{mode}] xong" + " " * 20)
            return r
        if r["status"] == "FAILED":
            raise EvalError(f"Đối chiếu {deck} [{mode}] lỗi: {r.get('error')}")
        print(f"  Đang đối chiếu {deck} [{mode}]… {r['progress']}%", end="\r")
        time.sleep(1.5)
    raise EvalError(f"Đối chiếu {deck} [{mode}] quá thời gian")


def predictions(rows, results):
    out = []
    for row in rows:
        res = results.get(row["deck"])
        slide = None
        if res:
            slide = next((s for s in res["slides"] if s["number"] == int(row["slide_number"])), None)
        out.append(None if slide is None else {
            "label": slide["label"], "content": slide["content"],
            "suggestions": [g["number"] for g in slide["suggestions"]]})
    return out


# ---------------- báo cáo ----------------

def commit():
    try:
        return subprocess.check_output(["git", "rev-parse", "--short", "HEAD"], text=True, cwd=ROOT).strip()
    except Exception:
        return "unknown"


def fmt(x):
    return "—" if x is None else f"{x:.3f}"


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="http://localhost:8080")
    ap.add_argument("--course", type=int, required=True)
    ap.add_argument("--gold", default=str(ROOT / "eval" / "gold" / "align.csv"))
    ap.add_argument("--thresholds", default=str(ROOT / "eval" / "thresholds.yaml"))
    ap.add_argument("--zip", default=None)
    ap.add_argument("--out", default=str(ROOT / "eval" / "results" / "align"))
    args = ap.parse_args()

    try:
        th = parse_thresholds(args.thresholds)
        rows = load_gold(args.gold)
        decks = list(dict.fromkeys(r["deck"] for r in rows))
        _, deck_docs = ensure_decks(args.base, args.course, decks, args.zip)
        results = {"hybrid": {}, "keyword": {}}
        for deck in decks:
            for mode in ("hybrid", "keyword"):
                results[mode][deck] = run_alignment(args.base, deck_docs[deck]["id"], deck, mode)
    except EvalError as e:
        print("DỪNG:", e)
        sys.exit(2)

    report = {"date": dt.date.today().isoformat(), "commit": commit(), "course": args.course,
              "gold": str(pathlib.Path(args.gold).relative_to(ROOT)), "thresholds": th,
              "config": {"embedding": "gemini-embedding-001 (768 chiều)", "align": "xem backend application.yml app.align.* "
                         "(boost 0,002, ngưỡng không có trong sách 0,68, RRF k=60, top-20 mỗi nhánh)"},
              "metrics": {}, "misses": []}
    for mode in ("hybrid", "keyword"):
        preds = predictions(rows, results[mode])
        for split in ("all", "dev", "test"):
            idx = [i for i, r in enumerate(rows) if split == "all" or r["split"] == split]
            report["metrics"][f"{mode}/{split}"] = metrics([rows[i] for i in idx], [preds[i] for i in idx])
        if mode == "hybrid":
            for r, p in zip(rows, preds):
                if score_one(r, p)[1] == 0:
                    report["misses"].append({"slide_id": r["slide_id"], "deck": r["deck"], "slide": int(r["slide_number"]),
                                             "title": r["slide_title"], "gold": r["gold_section"], "split": r["split"],
                                             "predicted": None if p is None else (p["label"] if p["label"] == NIB else p["suggestions"])})

    second = pathlib.Path(args.gold).with_name("align_kappa_second.csv")
    kap = None
    if second.exists():
        other = {r["slide_id"]: r["gold_section"] for r in csv.DictReader(open(second, encoding="utf-8"))}
        sub = [r for r in rows if r["in_kappa_subset"] == "true" and r["slide_id"] in other]
        kap = kappa([r["gold_section"] for r in sub], [other[r["slide_id"]] for r in sub])
    report["kappa"] = kap

    out = pathlib.Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    stem = f"{report['date']}_{report['commit']}"
    (out / f"{stem}.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")

    hy = report["metrics"]["hybrid/all"]
    floor, target = th.get("hit_at_3_floor"), th.get("hit_at_3_target")
    verdict = "ĐẠT mục tiêu" if hy["hit3"] >= target else "ĐẠT sàn" if hy["hit3"] >= floor else "KHÔNG ĐẠT sàn"
    lines = [f"# Đối chiếu slide → mục sách (US-17) — {report['date']}, commit `{report['commit']}`", "",
             f"Gold: `{report['gold']}` ({len(rows)} slide: dev {sum(r['split']=='dev' for r in rows)} — đã dùng hiệu chỉnh US-06, "
             f"test {sum(r['split']=='test' for r in rows)} — độc lập). Cấu hình: {report['config']['align']}; {report['config']['embedding']}.", "",
             f"**Ngưỡng (khóa {th.get('locked_on', '')}):** Hit@3 sàn {floor}, mục tiêu {target} trên toàn bộ {len(rows)} slide → **{verdict}** "
             f"(Hit@3 = {hy['hit3']:.3f}).", "",
             "| Chế độ / tập | n | Hit@1 | Hit@3 | MRR | Hit@3 nới (mục con) | NOT_IN_BOOK P / R |", "|---|---|---|---|---|---|---|"]
    for key, m in report["metrics"].items():
        lines.append(f"| {key} | {m['n']} | {m['hit1']:.3f} | {m['hit3']:.3f} | {m['mrr']:.3f} | {m['hit3_lenient']:.3f} | "
                     f"{fmt(m['nib_precision'])} / {fmt(m['nib_recall'])} |")
    lines += ["", f"κ (15 slide gán chung): {'chưa có — cần align_kappa_second.csv của người gán thứ hai' if kap is None else f'{kap:.3f}'}", "",
              "## 10 slide trượt đầu tiên (hybrid, khớp nghiêm ngặt)", "", "| Slide | Tập | Gold | Dự đoán |", "|---|---|---|---|"]
    for m in report["misses"][:10]:
        lines.append(f"| {m['deck']} #{m['slide']} — {m['title']} | {m['split']} | {m['gold']} | {m['predicted']} |")
    lines += ["", f"Tổng số slide trượt (hybrid): {len(report['misses'])}/{len(rows)}. Mẫu nhỏ (n=25 ở tập test): chênh dưới ~10 điểm % giữa hai chế độ là chưa đủ để kết luận."]
    (out / f"{stem}.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines[4:6 + len(report["metrics"]) + 4]))
    print("đã ghi", out / f"{stem}.json", "và .md")


if __name__ == "__main__":
    main()
