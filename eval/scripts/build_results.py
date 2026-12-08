"""Dựng dữ liệu trang Kết quả (US-19 R-19-6) từ eval/results/** + eval/thresholds.yaml.

Chạy: python -I eval/scripts/build_results.py  →  frontend/public/eval/results.json
verdict: PASS | FAIL | NONE (chưa chạy) | PENDING (chờ người chấm) | DEV (chỉ có số dev không độc lập) | INFO (tham khảo)
"""
import json
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]


def _flat(text, block):
    out, inside = {}, False
    for line in text.splitlines():
        if re.match(rf"^{block}:", line):
            inside = True
            continue
        if inside and re.match(r"^\S", line):
            break
        m = re.match(r'^\s+(\w+):\s*"?([^"#\n]*)"?', line) if inside else None
        if m:
            out[m.group(1)] = m.group(2).strip()
    return out


def _top(text, key):
    m = re.search(rf'^{key}:\s*"?([^"\n]*)"?', text, re.M)
    return m.group(1).strip() if m else ""


def num(x, digits=3):
    return f"{x:.{digits}f}".replace(".", ",")


def frac(s):
    a, b = s.split("/")
    return int(a), int(b)


def _latest(folder, pattern):
    files = sorted(pathlib.Path(folder).glob(pattern)) if pathlib.Path(folder).exists() else []
    return json.loads(files[-1].read_text(encoding="utf-8")) if files else None


def _latest_plain_qa(folder):
    """Lượt hỏi đáp 50 câu mới nhất: tên đúng <ngày>_<commit>.json, bỏ lượt thiếu vector US-25 (…_novec-0/30.json)."""
    files = sorted(p for p in pathlib.Path(folder).glob("*.json")
                   if re.fullmatch(r"\d{4}-\d{2}-\d{2}_[0-9a-f]+\.json", p.name)) if pathlib.Path(folder).exists() else []
    return json.loads(files[-1].read_text(encoding="utf-8")) if files else None


def row(metric, threshold, value, verdict, note=""):
    return {"metric": metric, "threshold": threshold, "value": value, "verdict": verdict, "note": note}


def build(results_dir, thresholds_path, commit):
    text = pathlib.Path(thresholds_path).read_text(encoding="utf-8")
    a, d, q = _flat(text, "align"), _flat(text, "discrepancy"), _flat(text, "qa")
    out = {"lockedOn": _top(text, "locked_on"), "lockedBy": _top(text, "locked_by"), "commit": commit, "sections": []}

    al = _latest(pathlib.Path(results_dir) / "align", "*_*.json")
    floor, target = float(a.get("hit_at_3_floor", 0.85)), float(a.get("hit_at_3_target", 0.9))
    rows = []
    if al:
        h = al["metrics"]["hybrid/all"]
        kw = al["metrics"].get("keyword/all", {})
        test = al["metrics"].get("hybrid/test")
        note = f"Baseline chỉ từ khóa {num(kw['hit3'])}" if kw else ""
        if test:
            note += f"; tập test độc lập {num(test['hit3'])} (n={test['n']})"
        rows.append(row("Hit@3", f"≥ {num(floor, 2)} (mục tiêu {num(target, 2)})", num(h["hit3"]),
                        "PASS" if h["hit3"] >= floor else "FAIL", note))
        rows.append(row("MRR", "—", num(h["mrr"]), "INFO", f"Hit@1 {num(h['hit1'])}; n={h['n']} slide"))
        k = al.get("kappa")
        rows.append(row("Kappa giữa người gán", f"mục tiêu {num(float(a.get('kappa_target', 0.6)), 1)}",
                        "—" if k is None else num(k), "NONE" if k is None else ("PASS" if k >= float(a.get("kappa_target", 0.6)) else "FAIL"),
                        "Trên 15 slide gán chung · chỉ báo" + ("; chờ người gán thứ hai" if k is None else "")))
    else:
        rows += [row("Hit@3", f"≥ {num(floor, 2)} (mục tiêu {num(target, 2)})", "—", "NONE"),
                 row("Kappa giữa người gán", "mục tiêu 0,6", "—", "NONE")]
    out["sections"].append({"id": "align", "title": "Đối chiếu slide → mục sách (US-17)",
                            "date": al and al["date"], "runCommit": al and al["commit"], "rows": rows})

    ds = _latest(pathlib.Path(results_dir) / "discrepancy", "*_test.json") or _latest(pathlib.Path(results_dir) / "discrepancy", "*_dev.json")
    pmin, rmin = float(d.get("precision_min", 0.8)), float(d.get("recall_min", 0.5))
    rows = []
    for name, key, th in (("Precision", "precision", pmin), ("Recall", "recall", rmin)):
        if not ds or ds["metrics"].get(key) is None:
            rows.append(row(name, f"≥ {num(th, 2)}", "—", "NONE"))
            continue
        v = ds["metrics"][key]
        dev = ds.get("split") == "dev"
        rows.append(row(name, f"≥ {num(th, 2)}", num(v), "DEV" if dev else ("PASS" if v >= th else "FAIL"),
                        (f"Tập dev {ds['metrics']['n']} khẳng định — không độc lập; tập test 70 chờ khóa" if dev else
                         f"Tập test {ds['metrics']['n']} khẳng định") + ("; mẫu nhỏ, sai số khoảng ±17 điểm" if name == "Recall" else "")))
    out["sections"].append({"id": "discrepancy", "title": "Rà soát lệch slide ↔ sách (US-18)",
                            "date": ds and ds["date"], "runCommit": ds and ds["commit"], "rows": rows})

    qa = _latest_plain_qa(pathlib.Path(results_dir) / "qa")
    cmin_a, cmin_b = frac(q.get("correct_min", "30/40"))
    amin_a, amin_b = frac(q.get("abstain_min", "7/10"))
    cpmin = float(q.get("citation_precision_min", 0.8))
    rows = []
    if qa:
        sc, au = qa.get("score"), qa["auto"]
        if sc:
            ok = sc["correct"] / sc["total"] >= cmin_a / cmin_b
            rows.append(row("Trả lời đúng", f"≥ {cmin_a}/{cmin_b}", f"{sc['correct']}/{sc['total']}",
                            ("PASS" if ok else "FAIL") if sc["official"] else "PENDING",
                            "Theo phân xử" if sc["official"] else "Sơ bộ (Claude chấm) — chờ Gemini chấm B và người dùng phân xử"))
        else:
            rows.append(row("Trả lời đúng", f"≥ {cmin_a}/{cmin_b}", "—", "PENDING", "Chờ người chấm"))
        cp = au.get("citation_precision")
        rows.append(row("Độ chính xác trích dẫn", f"≥ {num(cpmin, 2)}", "—" if cp is None else num(cp),
                        "NONE" if cp is None else ("PASS" if cp >= cpmin else "FAIL"),
                        f"{au.get('citation_correct', '?')}/{au.get('citation_total', '?')} trích dẫn CHÍNH đúng mục (hoặc mục con/cha trực tiếp)"))
        ab = au["abstain_correct"] / au["abstain_total"] if au["abstain_total"] else 0
        rows.append(row("Từ chối đúng khi không có", f"≥ {amin_a}/{amin_b}", f"{au['abstain_correct']}/{au['abstain_total']}",
                        "PASS" if ab >= amin_a / amin_b else "FAIL", f"Chỉ báo; từ chối nhầm {au.get('false_refusal', '?')}/{au.get('answerable_total', '?')}"))
    else:
        rows += [row("Trả lời đúng", f"≥ {cmin_a}/{cmin_b}", "—", "NONE"),
                 row("Độ chính xác trích dẫn", f"≥ {num(cpmin, 2)}", "—", "NONE"),
                 row("Từ chối đúng khi không có", f"≥ {amin_a}/{amin_b}", "—", "NONE")]
    rows.append(row("So với NotebookLM", f"trong khoảng ±{q.get('equivalence_band_points', '15')} điểm", "—", "NONE",
                    "Trên 25 câu chung · người dùng chạy tay 2 chế độ"))
    out["sections"].append({"id": "qa", "title": "Hỏi đáp có trích dẫn (US-19)",
                            "date": qa and qa["date"], "runCommit": qa and qa["commit"], "rows": rows})
    return out


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    try:
        commit = subprocess.check_output(["git", "rev-parse", "--short", "HEAD"], text=True, cwd=ROOT).strip()
    except Exception:
        commit = "unknown"
    data = build(ROOT / "eval" / "results", ROOT / "eval" / "thresholds.yaml", commit)
    target = ROOT / "frontend" / "public" / "eval" / "results.json"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    print("đã ghi", target)


if __name__ == "__main__":
    main()
