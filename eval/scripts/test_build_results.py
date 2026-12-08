"""Test dữ liệu trang Kết quả (US-19 R-19-6). Chạy: python -m unittest eval/scripts/test_build_results.py"""
import json
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import build_results as br  # noqa: E402

TH = '''locked_on: "2026-12-06"
locked_by: "Claude"
align:
  hit_at_3_floor: 0.85
  hit_at_3_target: 0.90
  kappa_target: 0.6
discrepancy:
  precision_min: 0.80
  recall_min: 0.50
qa:
  correct_min: "30/40"
  citation_precision_min: 0.80
  abstain_min: "7/10"
  equivalence_band_points: 15
'''


class BuildTest(unittest.TestCase):
    def _setup(self, d):
        root = pathlib.Path(d)
        (root / "align").mkdir()
        (root / "discrepancy").mkdir()
        (root / "qa").mkdir()
        (root / "align" / "2026-12-06_aaa.json").write_text(json.dumps({"date": "2026-12-06", "commit": "aaa", "kappa": None,
            "metrics": {"hybrid/all": {"n": 60, "hit1": 0.7, "hit3": 0.833, "mrr": 0.77}, "keyword/all": {"n": 60, "hit3": 0.667}}}), encoding="utf-8")
        (root / "discrepancy" / "2026-12-06_bbb_dev.json").write_text(json.dumps({"date": "2026-12-06", "commit": "bbb", "split": "dev",
            "metrics": {"precision": 1.0, "recall": 0.923, "n": 30}}), encoding="utf-8")
        (root / "qa" / "2026-12-06_ccc.json").write_text(json.dumps({"date": "2026-12-06", "commit": "ccc",
            "auto": {"abstain_correct": 9, "abstain_total": 10, "citation_precision": 0.9},
            "score": {"correct": 33, "total": 40, "official": False}}), encoding="utf-8")
        th = root / "t.yaml"
        th.write_text(TH, encoding="utf-8")
        return root, th

    def test_sections_and_verdicts(self):
        with tempfile.TemporaryDirectory() as d:
            root, th = self._setup(d)
            out = br.build(root, th, "head123")
            self.assertEqual(out["lockedOn"], "2026-12-06")
            self.assertEqual(out["lockedBy"], "Claude")
            self.assertEqual(out["commit"], "head123")
            ids = [s["id"] for s in out["sections"]]
            self.assertEqual(ids, ["align", "discrepancy", "qa"])
            align = {r["metric"]: r for r in out["sections"][0]["rows"]}
            self.assertEqual(align["Hit@3"]["verdict"], "FAIL")
            self.assertEqual(align["Hit@3"]["value"], "0,833")
            self.assertEqual(align["Kappa giữa người gán"]["verdict"], "NONE")
            disc = {r["metric"]: r for r in out["sections"][1]["rows"]}
            self.assertEqual(disc["Precision"]["verdict"], "DEV")
            qa = {r["metric"]: r for r in out["sections"][2]["rows"]}
            self.assertEqual(qa["Trả lời đúng"]["verdict"], "PENDING")
            self.assertEqual(qa["Từ chối đúng khi không có"]["verdict"], "PASS")
            self.assertEqual(qa["So với NotebookLM"]["verdict"], "NONE")

    def test_qa_ignores_vector_mode_runs(self):
        """S-19-3: bảng hỏi đáp lấy lượt 50 câu thường; lượt thiếu vector US-25 (…_novec-0/30.json) mới hơn cũng không được chen vào."""
        with tempfile.TemporaryDirectory() as d:
            root, th = self._setup(d)
            for mode in ("0", "30"):
                (root / "qa" / f"2026-12-08_ddd_novec-{mode}.json").write_text(json.dumps({"date": "2026-12-08", "commit": "ddd",
                    "auto": {"abstain_correct": 10, "abstain_total": 10, "citation_precision": 0.5},
                    "score": {"correct": 20, "total": 40, "official": False}, "vector_mode": mode}), encoding="utf-8")
            qa = br.build(root, th, "x")["sections"][2]
            self.assertEqual(qa["runCommit"], "ccc")
            self.assertEqual(qa["date"], "2026-12-06")

    def test_empty_dir(self):
        with tempfile.TemporaryDirectory() as d:
            th = pathlib.Path(d) / "t.yaml"
            th.write_text(TH, encoding="utf-8")
            out = br.build(pathlib.Path(d), th, "x")
            self.assertTrue(all(r["verdict"] == "NONE" for s in out["sections"] for r in s["rows"]))


if __name__ == "__main__":
    unittest.main()
