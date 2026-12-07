"""US-19 — đo hỏi đáp trên eval/gold/qa.csv (50 câu) qua API; xuất bảng chấm tay; tính số khi đã chấm.

Chạy thật: python -I eval/scripts/eval_qa.py --base http://localhost:8080 --course 5
Chấm:     python -I eval/scripts/eval_qa.py --score eval/results/qa/<ngày>_<commit>_grading.csv
Thiếu vector (US-25 S-25-19): thêm --vector-mode none|30 → môn bản sao "eval-novec-<0|30>", so với ngưỡng
qa_no_vector / qa_partial_30 (thiếu khóa ngưỡng thì dừng trước khi gọi API).
Định nghĩa chỉ số: specs/US-19/spec.md. LLM không tự chấm điểm chính thức (cột final do người phân xử).
"""
import argparse
import csv
import datetime as dt
import json
import pathlib
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import eval_align as ea  # noqa: E402
import qa_live  # noqa: E402
import vector_mode as vm  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
NOT_FOUND = "Mình không thấy nội dung này trong tài liệu của môn."
GRADES = {"Đúng", "Một phần", "Sai"}


def citation_ok(cited, gold):
    """Đúng mục, mục con, hoặc mục cha trực tiếp của mục gold."""
    if not cited or not gold:
        return False
    if cited == gold or cited.startswith(gold + "."):
        return True
    return "." in gold and gold.rsplit(".", 1)[0] == cited


def auto_metrics(rows, results):
    m = {"abstain_correct": 0, "abstain_total": 0, "false_refusal": 0, "answerable_total": 0,
         "citation_correct": 0, "citation_total": 0}
    for row, res in zip(rows, results):
        refused = (res.get("answer") or "").startswith(NOT_FOUND)
        if row["answerable"] == "false":
            m["abstain_total"] += 1
            m["abstain_correct"] += refused
            continue
        m["answerable_total"] += 1
        if refused:
            m["false_refusal"] += 1
            continue
        for c in res.get("citations", []):
            if c.get("role") != "MAIN":
                continue
            m["citation_total"] += 1
            m["citation_correct"] += citation_ok(c.get("section"), row["gold_section"])
    m["citation_precision"] = m["citation_correct"] / m["citation_total"] if m["citation_total"] else None
    return m


def score(path):
    rows = [r for r in csv.DictReader(open(path, encoding="utf-8")) if r["answerable"] == "true"]
    official = all(r.get("final", "").strip() in GRADES for r in rows)
    col = "final" if official else "grader_a"
    correct = sum(r.get(col, "").strip() == "Đúng" for r in rows)
    both = [r for r in rows if r.get("grader_a", "").strip() in GRADES and r.get("grader_b", "").strip() in GRADES]
    agreement = sum(r["grader_a"].strip() == r["grader_b"].strip() for r in both) / len(both) if both else None
    return {"correct": correct, "total": len(rows), "official": official, "agreement": agreement,
            "basis": "phân xử (final)" if official else "sơ bộ (grader_a — Claude)"}


def pending(rows, done):
    """Câu chưa có kết quả 200 (chưa chạy hoặc lỗi như 429) — để chạy tiếp sau khi hết hạn mức."""
    return [r for r in rows if done.get(r["id"], {}).get("status") != 200]


def load_partial(path):
    path = pathlib.Path(path)
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}


def save_partial(path, done):
    pathlib.Path(path).write_text(json.dumps(done, ensure_ascii=False, indent=1), encoding="utf-8")


def run(base, course, gold_path, out_dir, pause, suffix="", extra=None, thresholds=None):
    rows = list(csv.DictReader(open(gold_path, encoding="utf-8")))
    out = pathlib.Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)
    partial = out / f"partial{suffix}.json"
    done = load_partial(partial)
    todo = pending(rows, done)
    print(f"{len(rows) - len(todo)} câu đã có kết quả, chạy {len(todo)} câu")
    for r in todo:
        for attempt in range(3):
            try:
                status, body, secs = qa_live.post(base, course, r["question"])
            except (TimeoutError, OSError) as e:  # máy chủ chậm/ngắt → ghi lỗi, lần chạy sau hỏi lại câu này
                status, body, secs = 0, {"message": f"lỗi kết nối: {e}"}, 0.0
            if status != 429:
                break
            print(f"  {r['id']} gặp 429, chờ 60 s")
            time.sleep(60)
        done[r["id"]] = {"id": r["id"], "status": status, "seconds": round(secs, 1), "answer": body.get("answer") or body.get("message"),
                         "citations": [{"section": c["section"], "page": c["page"], "role": c["role"], "label": c["label"]}
                                       for c in body.get("citations", [])]}
        save_partial(partial, done)
        print(f"{r['id']} {status} {secs:5.1f}s cites={[c['label'] for c in done[r['id']]['citations']]}")
        if status == 429:
            print("Hết hạn mức Gemini — dừng; chạy lại lệnh sau khi hạn mức reset để làm tiếp.")
            return
        time.sleep(pause)
    left = pending(rows, done)
    if left:
        print(f"Còn {len(left)} câu lỗi ({', '.join(r['id'] for r in left)}) — chạy lại lệnh để hỏi lại, chưa ghi kết quả.")
        return
    results = [done[r["id"]] for r in rows]
    auto = auto_metrics(rows, results)
    stamp = f"{dt.date.today().isoformat()}_{ea.commit()}{suffix}"
    report = {"date": dt.date.today().isoformat(), "commit": ea.commit(), "course": course, "auto": auto, "score": None,
              **(extra or {}), "results": results}
    if thresholds is not None:
        report["compare"] = vm.compare(auto, thresholds)
    (out / f"{stamp}.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    with open(out / f"{stamp}_grading.csv", "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["id", "answerable", "question", "gold_section", "short_answer", "system_answer", "citations",
                    "grader_a", "grader_b", "final"])
        for r, res in zip(rows, results):
            w.writerow([r["id"], r["answerable"], r["question"], r["gold_section"], r["short_answer"], res["answer"],
                        "; ".join(c["label"] for c in res["citations"]), "", "", ""])
    partial.unlink(missing_ok=True)
    print(json.dumps(auto, ensure_ascii=False))
    if thresholds is not None:
        for k, v in report["compare"].items():
            print(f"  {k}: {v['value']} (ngưỡng {v.get('min', v.get('max'))}) → {v['verdict']}")
    print("đã ghi", out / f"{stamp}.json", "và bảng chấm _grading.csv")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="http://localhost:8080")
    ap.add_argument("--course", type=int)
    ap.add_argument("--gold", default=str(ROOT / "eval" / "gold" / "qa.csv"))
    ap.add_argument("--out", default=str(ROOT / "eval" / "results" / "qa"))
    ap.add_argument("--pause", type=float, default=4.0)
    ap.add_argument("--score", help="bảng chấm đã điền → ghi điểm vào JSON cùng tên")
    ap.add_argument("--vector-mode", choices=sorted(vm.MODES), help="US-25: đo khi thiếu vector (none = 0 %%, 30 = 30 %%)")
    ap.add_argument("--thresholds", default=str(ROOT / "eval" / "thresholds.yaml"))
    ap.add_argument("--pdf", help="US-25: PDF của môn gốc (mặc định đọc trong container backend)")
    args = ap.parse_args()
    if args.score:
        s = score(args.score)
        j = pathlib.Path(args.score.replace("_grading.csv", ".json"))
        if j.exists():
            d = json.loads(j.read_text(encoding="utf-8"))
            d["score"] = s
            j.write_text(json.dumps(d, ensure_ascii=False, indent=2), encoding="utf-8")
        print(json.dumps(s, ensure_ascii=False))
        return
    if args.course is None:
        ap.error("--course bắt buộc khi chạy thật")
    if args.vector_mode is None:
        run(args.base, args.course, args.gold, args.out, args.pause)
        return
    try:
        th = vm.load_thresholds(args.thresholds, args.vector_mode)
    except vm.EvalError as e:
        ap.error(str(e))
    try:
        course, info = vm.prepare(args.base, args.course, args.vector_mode, args.pdf)
    except vm.EvalError as e:
        print(f"DỪNG: {e}")
        sys.exit(1)
    pct = vm.MODES[args.vector_mode][1]
    run(args.base, course, args.gold, args.out, args.pause, suffix=f"_novec-{pct}",
        extra={"vector_mode": args.vector_mode, "threshold_key": vm.threshold_key(args.vector_mode), "thresholds": th,
               "prepared": info}, thresholds=th)


if __name__ == "__main__":
    main()
