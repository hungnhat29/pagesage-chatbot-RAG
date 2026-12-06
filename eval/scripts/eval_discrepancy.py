"""US-18 — đo rà soát lệch (US-08) trên bộ khẳng định gold, qua đúng API của web.

Chạy:  python -I eval/scripts/eval_discrepancy.py --base http://localhost:8080 --course 5 --split dev
       (--split test: chỉ khi eval/gold/locked/discrepancy-test.csv đã khóa bằng sha256 trong thresholds.yaml)
Ghi:   eval/results/discrepancy/<ngày>_<commit>_<split>.json + .md
Cách đo: specs/US-18/spec.md. Chỉ thư viện chuẩn.
"""
import argparse
import csv
import datetime as dt
import hashlib
import json
import pathlib
import re
import sys
import time
import unicodedata

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import eval_align as ea  # noqa: E402  (dùng lại _req, _upload, _wait_job, commit)

ROOT = pathlib.Path(__file__).resolve().parents[2]
GOLD_COLUMNS = ["id", "claim_en", "kind", "gold_label", "source_section", "source_page", "note"]
LABELS = ["CONFLICT", "CONSISTENT", "NOT_FOUND"]
EvalError = ea.EvalError


def load_gold(path):
    path = pathlib.Path(path)
    if not path.exists():
        raise EvalError(f"Không đọc được gold: {path}")
    with open(path, encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    if not rows:
        raise EvalError(f"Gold rỗng: {path}")
    return rows


# ---------------- PDF tối giản: mỗi trang một khẳng định ----------------

def _ascii(s):
    s = s.replace("“", '"').replace("”", '"').replace("‘", "'").replace("’", "'").replace("–", "-").replace("—", "-")
    s = s.replace("đ", "d").replace("Đ", "D")
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode("ascii")
    return s


def _esc(s):
    return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


def _wrap(text, width=80):
    words, lines, cur = text.split(), [], ""
    for w in words:
        if cur and len(cur) + 1 + len(w) > width:
            lines.append(cur)
            cur = w
        else:
            cur = (cur + " " + w).strip()
    if cur:
        lines.append(cur)
    return lines


def build_pdf(claims):
    """claims: [(id, text)] → bytes PDF (Helvetica 14, mỗi trang: 'Claim <id>' rồi nội dung)."""
    objs = []
    n = len(claims)
    page_ids = [4 + 2 * i for i in range(n)]
    objs.append(b"<< /Type /Catalog /Pages 2 0 R >>")
    objs.append(("<< /Type /Pages /Kids [" + " ".join(f"{p} 0 R" for p in page_ids) + f"] /Count {n} >>").encode())
    objs.append(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")
    for i, (cid, text) in enumerate(claims):
        lines = [f"Claim {_ascii(cid)}"] + _wrap(_ascii(text))
        ops, y = [], 740
        for line in lines:
            ops.append(f"BT /F1 14 Tf 72 {y} Td ({_esc(line)}) Tj ET")
            y -= 22
        stream = "\n".join(ops).encode("latin-1")
        objs.append(f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 3 0 R >> >> "
                    f"/Contents {page_ids[i] + 1} 0 R >>".encode())
        objs.append(b"<< /Length " + str(len(stream)).encode() + b" >>\nstream\n" + stream + b"\nendstream")
    out = bytearray(b"%PDF-1.4\n")
    offsets = []
    for k, body in enumerate(objs, start=1):
        offsets.append(len(out))
        out += f"{k} 0 obj\n".encode() + body + b"\nendobj\n"
    xref = len(out)
    out += f"xref\n0 {len(objs) + 1}\n0000000000 65535 f \n".encode()
    for off in offsets:
        out += f"{off:010d} 00000 n \n".encode()
    out += f"trailer\n<< /Size {len(objs) + 1} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()
    return bytes(out)


# ---------------- chỉ số ----------------

def page_label(labels):
    if "CONFLICT" in labels:
        return "CONFLICT"
    if "CONSISTENT" in labels:
        return "CONSISTENT"
    return "NOT_FOUND"


def metrics(gold, pred):
    conf = {g: {p: 0 for p in LABELS} for g in LABELS}
    for g, p in zip(gold, pred):
        conf[g][p] += 1
    tp = conf["CONFLICT"]["CONFLICT"]
    pred_c = sum(conf[g]["CONFLICT"] for g in LABELS)
    gold_c = sum(conf["CONFLICT"].values())
    return {"n": len(gold), "precision": tp / pred_c if pred_c else None, "recall": tp / gold_c if gold_c else None,
            "tp": tp, "predicted_conflict": pred_c, "gold_conflict": gold_c, "confusion": conf}


def predict(items, n_pages):
    """Nhãn dự đoán theo trang (1 trang = 1 khẳng định gold); trang không có khẳng định nào → NOT_FOUND (S-18-B)."""
    by_page = {}
    for it in items:
        by_page.setdefault(it["slideNumber"], []).append(it["label"])
    return [page_label(by_page.get(i + 1, [])) for i in range(n_pages)]


def verdict(m, th):
    """So với ngưỡng đọc từ thresholds.yaml — không có tham số ghi đè (S-18-5)."""
    ok = (m["precision"] is not None and m["precision"] >= th["precision_min"]
          and m["recall"] is not None and m["recall"] >= th["recall_min"])
    return "ĐẠT" if ok else "KHÔNG ĐẠT"


def split_note(split):
    return " **Split dev do Claude (người chỉnh prompt) viết — KHÔNG phải số độc lập.**" if split == "dev" else ""


# ---------------- ngưỡng + khóa tập test ----------------

def parse_thresholds(path):
    text = pathlib.Path(path).read_text(encoding="utf-8")
    out, inside = {}, False
    for line in text.splitlines():
        if re.match(r"^discrepancy:", line):
            inside = True
            continue
        if inside and re.match(r"^\S", line):
            break
        m = re.match(r'^\s+(\w+):\s*"?([^"#\n]*)"?', line) if inside else None
        if m:
            v = m.group(2).strip()
            try:
                out[m.group(1)] = float(v)
            except ValueError:
                out[m.group(1)] = v
    return out


def check_test_hash(gold_path, thresholds_path):
    want = str(parse_thresholds(thresholds_path).get("test_sha256", ""))
    path = pathlib.Path(gold_path)
    have = hashlib.sha256(path.read_bytes()).hexdigest() if path.exists() else None
    if not re.fullmatch(r"[0-9a-f]{64}", want) or have != want:
        raise EvalError("Tập test chưa khóa hoặc đã bị sửa (sha256 không khớp eval/thresholds.yaml) — không chạy.")


def check_not_run(out_dir, prompt_version):
    for p in pathlib.Path(out_dir).glob("*_test.json"):
        try:
            d = json.loads(p.read_text(encoding="utf-8"))
        except ValueError:
            continue
        if d.get("split") == "test" and d.get("prompt") == prompt_version:
            raise EvalError("Tập test đã chạy cho phiên bản prompt này.")


def prompt_version():
    first = (ROOT / "backend" / "src" / "main" / "resources" / "prompts" / "discrepancy-judge.md").read_text(encoding="utf-8")
    m = re.search(r"prompt:\s*([\w-]+ v\d+)", first)
    return m.group(1) if m else "unknown"


# ---------------- chạy ----------------

def run_review(base, course, deck_name, pdf):
    c = ea._req(base, "GET", f"/api/courses/{course}")
    if not c.get("mainDocument") or c["mainDocument"]["status"] != "READY":
        raise EvalError(f"Môn {course} chưa có giáo trình CHÍNH READY")
    deck = next((d for d in c.get("secondaryDocuments", []) if d["filename"] == deck_name and d["status"] == "READY"), None)
    if deck is None:
        up = ea._upload(base, course, deck_name, pdf)
        ea._wait_job(base, up["jobId"], f"Đang đọc {deck_name}")
        doc_id = up["documentId"]
    else:
        doc_id = deck["id"]
    ea._req(base, "POST", f"/api/documents/{doc_id}/discrepancies")
    for _ in range(2000):
        r = ea._req(base, "GET", f"/api/documents/{doc_id}/discrepancies")
        if r["status"] == "DONE":
            print(" " * 60, end="\r")
            return r
        if r["status"] == "FAILED":
            raise EvalError(f"Rà soát lỗi: {r.get('error')}")
        print(f"  Đang rà soát {deck_name}… {r['progress']}%", end="\r")
        time.sleep(3)
    raise EvalError("Rà soát quá thời gian")


def fmt(x):
    return "—" if x is None else f"{x:.3f}"


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="http://localhost:8080")
    ap.add_argument("--course", type=int, required=True)
    ap.add_argument("--split", choices=["dev", "test"], default="dev")
    ap.add_argument("--thresholds", default=str(ROOT / "eval" / "thresholds.yaml"))
    ap.add_argument("--out", default=str(ROOT / "eval" / "results" / "discrepancy"))
    args = ap.parse_args()
    gold_path = ROOT / "eval" / "gold" / ("discrepancy-dev.csv" if args.split == "dev" else "locked/discrepancy-test.csv")
    pv = prompt_version()
    try:
        if args.split == "test":
            check_test_hash(gold_path, args.thresholds)
            check_not_run(args.out, pv)
        rows = load_gold(gold_path)
        th = parse_thresholds(args.thresholds)
        pdf = build_pdf([(r["id"], r["claim_en"]) for r in rows])
        deck = f"eval-{args.split}-claims-{hashlib.sha256(pdf).hexdigest()[:8]}.pdf"
        res = run_review(args.base, args.course, deck, pdf)
    except EvalError as e:
        print("DỪNG:", e)
        sys.exit(2)

    pred = predict(res["items"], len(rows))
    gold = [r["gold_label"] for r in rows]
    m = metrics(gold, pred)
    by_kind = {}
    for r, p in zip(rows, pred):
        k = by_kind.setdefault(r["kind"], {"n": 0, "predicted_conflict": 0})
        k["n"] += 1
        k["predicted_conflict"] += p == "CONFLICT"
    planted = [i for i, r in enumerate(rows) if r["kind"].startswith("planted_")]
    real = [i for i, r in enumerate(rows) if r["kind"] == "real" and r["gold_label"] == "CONFLICT"]
    para = [i for i, r in enumerate(rows) if r["kind"] == "paraphrase"]
    rec = lambda idx: (sum(pred[i] == "CONFLICT" for i in idx) / len(idx)) if idx else None  # noqa: E731

    report = {"date": dt.date.today().isoformat(), "commit": ea.commit(), "split": args.split, "prompt": pv,
              "gold": str(gold_path.relative_to(ROOT)), "thresholds": {k: th.get(k) for k in ("precision_min", "recall_min")},
              "metrics": m, "recall_planted": rec(planted), "recall_real": rec(real), "false_alarm_paraphrase": rec(para),
              "by_kind": by_kind,
              "rows": [{"id": r["id"], "kind": r["kind"], "gold": g, "pred": p} for r, g, p in zip(rows, gold, pred)]}
    out = pathlib.Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    stem = f"{report['date']}_{report['commit']}_{args.split}"
    (out / f"{stem}.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")

    pmin, rmin = th.get("precision_min"), th.get("recall_min")
    lines = [f"# Rà soát lệch (US-18) — {report['date']}, commit `{report['commit']}`, split `{args.split}`", "",
             f"Gold `{report['gold']}` ({len(rows)} khẳng định) · prompt `{pv}` · Gemini thật."
             + split_note(args.split), "",
             f"**Ngưỡng (khóa trước):** precision ≥ {pmin}, recall ≥ {rmin} → **{verdict(m, th)}**", "",
             "| Chỉ số | Giá trị |", "|---|---|",
             f"| Precision lớp mâu thuẫn | {fmt(m['precision'])} ({m['tp']}/{m['predicted_conflict']}) |",
             f"| Recall lớp mâu thuẫn | {fmt(m['recall'])} ({m['tp']}/{m['gold_conflict']}) |",
             f"| Recall trên cài cắm | {fmt(report['recall_planted'])} |", f"| Recall trên lệch thật | {fmt(report['recall_real'])} |",
             f"| Báo động giả trên diễn đạt lại | {fmt(report['false_alarm_paraphrase'])} |", "",
             "## Ma trận nhầm (hàng = gold, cột = dự đoán)", "", "| | CONFLICT | CONSISTENT | NOT_FOUND |", "|---|---|---|---|"]
    for g in LABELS:
        lines.append(f"| {g} | " + " | ".join(str(m["confusion"][g][p]) for p in LABELS) + " |")
    lines += ["", "## Theo kiểu", "", "| Kiểu | n | Dự đoán CONFLICT |", "|---|---|---|"]
    for k, v in sorted(by_kind.items()):
        lines.append(f"| {k} | {v['n']} | {v['predicted_conflict']} |")
    lines += ["", "## Sai", "", "| ID | Kiểu | Gold | Dự đoán |", "|---|---|---|---|"]
    for r in report["rows"]:
        if r["gold"] != r["pred"]:
            lines.append(f"| {r['id']} | {r['kind']} | {r['gold']} | {r['pred']} |")
    lines += ["", f"Mẫu nhỏ (n={len(rows)}): sai số lớn, coi là chỉ báo."]
    (out / f"{stem}.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines[4:14]))
    print("đã ghi", out / f"{stem}.json")


if __name__ == "__main__":
    main()
