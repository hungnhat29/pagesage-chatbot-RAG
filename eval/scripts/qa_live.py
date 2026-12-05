"""Kiểm thật hỏi đáp (US-12 T-35, R-11-2): gửi từng câu tới API như người dùng, ghi kết quả + bảng chấm tay.

Chạy:  python -I eval/scripts/qa_live.py --base http://localhost:8080 --course 5 \
         --questions eval/manual/qa-s2-20.csv --out eval/results/qa-s2 [--docker-logs]
--docker-logs: đọc `docker compose logs backend` từ lúc bắt đầu chạy để lấy danh sách mục đã tìm cho mỗi câu (R-11-2).
Chỉ dùng thư viện chuẩn. Gọi Gemini thật — KHÔNG phải test tự động.
"""
import argparse
import csv
import datetime as dt
import json
import pathlib
import re
import subprocess
import time
import urllib.error
import urllib.request

NOT_FOUND = "Mình không thấy nội dung này trong tài liệu của môn."


def post(base, course, question):
    req = urllib.request.Request(f"{base}/api/courses/{course}/qa", method="POST",
                                 data=json.dumps({"question": question}).encode("utf-8"),
                                 headers={"content-type": "application/json; charset=utf-8"})
    t0 = time.time()
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.status, json.loads(r.read().decode("utf-8")), time.time() - t0
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode("utf-8") or "{}"), time.time() - t0


def commit():
    try:
        return subprocess.check_output(["git", "rev-parse", "--short", "HEAD"], text=True).strip()
    except Exception:
        return "unknown"


def sections_from_logs(since):
    """Mỗi dòng 'qa course=… sections=[…]' (hoặc từ chối tầng 1) theo thứ tự thời gian, từ thời điểm since."""
    out = []
    text = subprocess.run(["docker", "compose", "logs", "--no-color", "--since", since, "backend"],
                          capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
    for line in text.splitlines():
        m = re.search(r"qa course=\d+ .*sections=\[(.*)]", line)
        if m:
            out.append([x.strip() for x in re.findall(r"([^\[\],]+?), (?:tr\.|slide) \d+", m.group(1))])
        elif re.search(r"qa course=\d+ từ chối tầng 1", line):
            out.append(["<từ chối tầng 1>"])
    return out


def main():
    import sys
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="http://localhost:8080")
    ap.add_argument("--course", type=int, required=True)
    ap.add_argument("--questions", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--docker-logs", action="store_true")
    ap.add_argument("--pause", type=float, default=4.0, help="giây nghỉ giữa các câu (free tier)")
    args = ap.parse_args()

    rows = list(csv.DictReader(open(args.questions, encoding="utf-8")))
    since = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    results = []
    for r in rows:
        status, body, secs = post(args.base, args.course, r["question"])
        refused = status == 200 and body.get("answer", "").startswith(NOT_FOUND)
        results.append({**r, "status": status, "seconds": round(secs, 1), "answer": body.get("answer") or body.get("message"),
                        "citations": [c["label"] + (" PHỤ" if c["role"] == "SECONDARY" else "") for c in body.get("citations", [])],
                        "refused": refused})
        print(f"{r['id']} {status} {secs:5.1f}s refused={refused} cites={results[-1]['citations']}")
        time.sleep(args.pause)

    if args.docker_logs:
        found = sections_from_logs(since)
        if len(found) == len(results):
            for r, secs_ in zip(results, found):
                r["retrieved"] = secs_
                exp = [x for x in r.get("expected_sections", "").split(";") if x]
                # mục kỳ vọng hoặc mục con của nó (vd 3.3.2 thuộc 3.3) có trong ngữ cảnh
                r["expected_in_context"] = any(any(x == e or x.startswith(e + ".") for x in secs_) for e in exp) if exp else None
        else:
            print(f"cảnh báo: {len(found)} dòng log cho {len(results)} câu — bỏ qua phần ngữ cảnh")

    out = pathlib.Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    stamp = f"{dt.date.today().isoformat()}_{commit()}"
    (out / f"{stamp}.json").write_text(json.dumps({"date": dt.date.today().isoformat(), "commit": commit(),
                                                   "course": args.course, "results": results}, ensure_ascii=False, indent=2),
                                       encoding="utf-8")
    print("đã ghi", out / f"{stamp}.json")


if __name__ == "__main__":
    main()
