"""Test US-18 (không gọi mạng). Chạy: python -m unittest eval/scripts/test_eval_discrepancy.py"""
import hashlib
import pathlib
import re
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import eval_discrepancy as ed  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
KINDS = {"planted_number", "planted_negation", "planted_entity", "planted_definition", "planted_version",
         "consistent", "paraphrase", "not_in_book", "real"}


class GoldTest(unittest.TestCase):
    def test_s18_1_dev_gold(self):
        rows = ed.load_gold(ROOT / "eval" / "gold" / "discrepancy-dev.csv")
        self.assertEqual(len(rows), 30)
        self.assertEqual(list(rows[0].keys()), ed.GOLD_COLUMNS)
        kinds = {r["kind"] for r in rows}
        self.assertTrue({"planted_number", "planted_negation", "planted_entity", "planted_definition", "planted_version",
                         "consistent", "paraphrase", "not_in_book", "real"} <= kinds)
        for r in rows:
            self.assertIn(r["kind"], KINDS, r["id"])
            self.assertIn(r["gold_label"], {"CONFLICT", "CONSISTENT", "NOT_FOUND"}, r["id"])
            if r["gold_label"] != "NOT_FOUND":
                self.assertTrue(r["source_section"], r["id"])
            self.assertTrue(r["claim_en"].isascii(), r["id"])

    def test_s18_e_missing(self):
        with self.assertRaises(ed.EvalError):
            ed.load_gold(pathlib.Path(tempfile.gettempdir()) / "khong-co.csv")


class PdfTest(unittest.TestCase):
    def test_s18_2_pdf_pages(self):
        data = ed.build_pdf([("D-01", "A stack is LIFO."), ("D-02", "Queues are FIFO (first-in, first-out)."),
                             ("D-03", "Ngăn xếp có đỉnh – “top”.")])
        self.assertTrue(data.startswith(b"%PDF-"))
        self.assertEqual(len(re.findall(rb"/Type /Page\b", data)), 3)
        self.assertTrue(data.rstrip().endswith(b"%%EOF"))
        self.assertIn(b"(Claim D-02) Tj", data)
        self.assertIn(rb"(Queues are FIFO \(first-in, first-out\).) Tj", data)


class MetricsTest(unittest.TestCase):
    def test_s18_3_page_label_and_metrics(self):
        self.assertEqual([ed.page_label(x) for x in (["CONFLICT"], ["CONSISTENT"], ["CONSISTENT", "CONFLICT"], [])],
                         ["CONFLICT", "CONSISTENT", "CONFLICT", "NOT_FOUND"])
        gold = ["CONFLICT", "CONFLICT", "CONSISTENT", "NOT_FOUND"]
        pred = ["CONFLICT", "CONSISTENT", "CONFLICT", "NOT_FOUND"]
        m = ed.metrics(gold, pred)
        self.assertAlmostEqual(m["precision"], 0.5)
        self.assertAlmostEqual(m["recall"], 0.5)
        self.assertEqual(m["confusion"]["CONFLICT"]["CONSISTENT"], 1)
        self.assertEqual(m["confusion"]["CONSISTENT"]["CONFLICT"], 1)
        self.assertEqual(m["confusion"]["NOT_FOUND"]["NOT_FOUND"], 1)

    def test_no_predicted_conflict_precision_none(self):
        self.assertIsNone(ed.metrics(["CONFLICT"], ["NOT_FOUND"])["precision"])


class HashTest(unittest.TestCase):
    def _thresholds(self, d, sha):
        p = pathlib.Path(d) / "t.yaml"
        p.write_text(f'locked_on: "2026-12-06"\ndiscrepancy:\n  test_sha256: "{sha}"\n  precision_min: 0.80\n  recall_min: 0.50\n',
                     encoding="utf-8")
        return p

    def test_s18_4_hash_mismatch_or_placeholder_refuses(self):
        with tempfile.TemporaryDirectory() as d:
            gold = pathlib.Path(d) / "test.csv"
            gold.write_text("id\n", encoding="utf-8")
            for sha in ("<điền sau khi khóa tập test>", "0" * 64):
                with self.assertRaises(ed.EvalError) as cm:
                    ed.check_test_hash(gold, self._thresholds(d, sha))
                self.assertIn("Tập test chưa khóa hoặc đã bị sửa", str(cm.exception))

    def test_hash_match_ok_and_thresholds_read(self):
        with tempfile.TemporaryDirectory() as d:
            gold = pathlib.Path(d) / "test.csv"
            gold.write_text("id\n", encoding="utf-8")
            t = self._thresholds(d, hashlib.sha256(gold.read_bytes()).hexdigest())
            ed.check_test_hash(gold, t)
            th = ed.parse_thresholds(t)
            self.assertEqual(th["precision_min"], 0.80)
            self.assertEqual(th["recall_min"], 0.50)

    def test_s18_4_test_already_run_for_prompt(self):
        with tempfile.TemporaryDirectory() as d:
            out = pathlib.Path(d)
            (out / "2026-12-06_abc_test.json").write_text('{"prompt": "discrepancy-judge v2", "split": "test"}', encoding="utf-8")
            with self.assertRaises(ed.EvalError) as cm:
                ed.check_not_run(out, "discrepancy-judge v2")
            self.assertIn("Tập test đã chạy cho phiên bản prompt này.", str(cm.exception))
            ed.check_not_run(out, "discrepancy-judge v3")


if __name__ == "__main__":
    unittest.main()


class PredictTest(unittest.TestCase):
    def test_s18_b_page_without_items_is_not_found(self):
        items = [{"slideNumber": 1, "label": "CONSISTENT"}, {"slideNumber": 1, "label": "CONFLICT"},
                 {"slideNumber": 3, "label": "CONSISTENT"}]
        self.assertEqual(ed.predict(items, 4), ["CONFLICT", "NOT_FOUND", "CONSISTENT", "NOT_FOUND"])


class VerdictTest(unittest.TestCase):
    def test_s18_5_verdict_from_locked_thresholds(self):
        th = {"precision_min": 0.80, "recall_min": 0.50}
        self.assertEqual(ed.verdict({"precision": 0.8, "recall": 0.5}, th), "ĐẠT")
        self.assertEqual(ed.verdict({"precision": 0.79, "recall": 0.9}, th), "KHÔNG ĐẠT")
        self.assertEqual(ed.verdict({"precision": None, "recall": 0.9}, th), "KHÔNG ĐẠT")

    def test_s18_5_no_threshold_override_flag(self):
        src = (pathlib.Path(__file__).parent / "eval_discrepancy.py").read_text(encoding="utf-8")
        flags = set(re.findall(r'add_argument\("--([\w-]+)"', src))
        self.assertEqual(flags, {"base", "course", "split", "thresholds", "out"})
        self.assertFalse({"precision", "recall", "precision-min", "recall-min"} & flags)

    def test_s18_5_dev_split_marked_not_independent(self):
        self.assertIn("KHÔNG phải số độc lập", ed.split_note("dev"))
        self.assertEqual(ed.split_note("test"), "")


class RunReviewTest(unittest.TestCase):
    def setUp(self):
        import test_eval_align as ta
        self.ta = ta
        self._sleep = ed.time.sleep
        ed.time.sleep = lambda s: None

    def tearDown(self):
        ed.time.sleep = self._sleep

    def test_s18_l_prints_progress(self):
        import contextlib
        import io
        api = self.ta._FakeApi()
        try:
            buf = io.StringIO()
            with contextlib.redirect_stdout(buf):
                res = ed.run_review(api.base, 5, "d.ppt", b"%PDF")
            self.assertEqual(res["status"], "DONE")
            self.assertIn("Đang rà soát d.ppt… 40%", buf.getvalue())
        finally:
            api.close()

    def test_s18_x_failed_job_stops_with_reason(self):
        api = self.ta._FakeApi(fail=True)
        try:
            with self.assertRaises(ed.EvalError) as cm:
                ed.run_review(api.base, 5, "d.ppt", b"%PDF")
            self.assertIn("Rà soát lỗi: Có lỗi khi đối chiếu.", str(cm.exception))
        finally:
            api.close()
