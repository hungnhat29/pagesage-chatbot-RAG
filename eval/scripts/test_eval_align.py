"""Test US-17 (không gọi mạng): định dạng gold, công thức chỉ số, κ, khóa ngưỡng.

Chạy: python -m unittest eval/scripts/test_eval_align.py  (từ thư mục gốc repo)
"""
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import eval_align as ea  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]


def gold(gs, alt=""):
    return {"slide_id": "x", "deck": "d.ppt", "slide_number": "1", "gold_section": gs, "alt_sections": alt, "split": "test",
            "in_kappa_subset": "false"}


class GoldFormatTest(unittest.TestCase):
    def test_s17_1_gold_has_60_rows_35_dev_25_test_15_kappa(self):
        rows = ea.load_gold(ROOT / "eval" / "gold" / "align.csv")
        self.assertEqual(len(rows), 60)
        self.assertEqual(sum(r["split"] == "dev" for r in rows), 35)
        self.assertEqual(sum(r["split"] == "test" for r in rows), 25)
        self.assertEqual(sum(r["in_kappa_subset"] == "true" for r in rows), 15)
        for r in rows:
            if r["gold_section"] != "NOT_IN_BOOK":
                self.assertTrue(r["gold_printed_page"].isdigit(), r["slide_id"])
        self.assertEqual(list(rows[0].keys()), ea.GOLD_COLUMNS)

    def test_s17_e_missing_gold_is_clear_error(self):
        with self.assertRaises(ea.EvalError):
            ea.load_gold(pathlib.Path(tempfile.gettempdir()) / "khong-co-tep.csv")


class MetricsTest(unittest.TestCase):
    def test_s17_2_definition(self):
        rows = [gold("6.1"), gold("3.2", "3.2.1"), gold("NOT_IN_BOOK"), gold("7.1")]
        preds = [
            {"label": "IN_BOOK", "suggestions": ["6.1.1", "6.1", "6.2"], "content": True},
            {"label": "IN_BOOK", "suggestions": ["3.2.1", "3.4"], "content": True},
            {"label": "NOT_IN_BOOK", "suggestions": [], "content": True},
            {"label": "IN_BOOK", "suggestions": ["7", "7.3"], "content": True},
        ]
        m = ea.metrics(rows, preds)
        self.assertEqual(m["n"], 4)
        self.assertAlmostEqual(m["hit1"], 0.5)
        self.assertAlmostEqual(m["hit3"], 0.75)
        self.assertAlmostEqual(m["mrr"], 0.625)
        self.assertAlmostEqual(m["hit3_lenient"], 0.75)  # 7 là mục cha của 7.1, không tính

    def test_lenient_counts_descendants_only(self):
        m = ea.metrics([gold("7.5")], [{"label": "IN_BOOK", "suggestions": ["3.4", "7.5.2"], "content": True}])
        self.assertEqual(m["hit3"], 0)
        self.assertEqual(m["hit3_lenient"], 1)

    def test_not_in_book_label_or_no_content_is_miss_for_section_gold(self):
        m = ea.metrics([gold("6.1"), gold("6.1")], [
            {"label": "NOT_IN_BOOK", "suggestions": [], "content": True},
            {"label": None, "suggestions": [], "content": False}])
        self.assertEqual(m["hit3"], 0)

    def test_s17_b_missing_slide_counts_as_miss(self):
        m = ea.metrics([gold("6.1")], [None])
        self.assertEqual(m["hit3"], 0)
        self.assertEqual(m["missing"], 1)

    def test_not_in_book_precision_recall(self):
        rows = [gold("NOT_IN_BOOK"), gold("NOT_IN_BOOK"), gold("6.1")]
        preds = [{"label": "NOT_IN_BOOK", "suggestions": [], "content": True},
                 {"label": "IN_BOOK", "suggestions": ["6.1"], "content": True},
                 {"label": "NOT_IN_BOOK", "suggestions": [], "content": True}]
        m = ea.metrics(rows, preds)
        self.assertAlmostEqual(m["nib_precision"], 0.5)
        self.assertAlmostEqual(m["nib_recall"], 0.5)


class KappaTest(unittest.TestCase):
    def test_s17_3_cohen_kappa(self):
        a = ["6.1"] * 5 + ["6.2"] * 5 + ["3.2"] * 5
        b = ["6.1"] * 4 + ["6.2"] + ["6.2"] * 4 + ["3.2"] + ["3.2"] * 4 + ["6.1"]
        # trùng 12/15; mỗi người 5/5/5 nhãn → p_e = (5·5 + 5·5 + 5·5)/225 = 75/225
        po, pe = 12 / 15, 75 / 225
        self.assertAlmostEqual(ea.kappa(a, b), (po - pe) / (1 - pe))

    def test_kappa_none_when_missing(self):
        self.assertIsNone(ea.kappa([], []))


class ThresholdTest(unittest.TestCase):
    def test_s17_4_unlocked_thresholds_refuse_to_run(self):
        with tempfile.TemporaryDirectory() as d:
            p = pathlib.Path(d) / "t.yaml"
            p.write_text('locked_on: "<YYYY-MM-DD>"\nlocked_by: "<tên>"\nalign:\n  hit_at_3_floor: 0.85\n', encoding="utf-8")
            with self.assertRaises(ea.EvalError) as cm:
                ea.parse_thresholds(p)
            self.assertIn("Ngưỡng chưa khóa", str(cm.exception))

    def test_locked_thresholds_parse(self):
        with tempfile.TemporaryDirectory() as d:
            p = pathlib.Path(d) / "t.yaml"
            p.write_text('locked_on: "2026-12-06"\nlocked_by: "x"\nalign:            # US-17\n  hit_at_3_floor: 0.85\n'
                         '  hit_at_3_target: 0.90\ndiscrepancy:\n  precision_min: 0.80\n', encoding="utf-8")
            t = ea.parse_thresholds(p)
            self.assertEqual(t["hit_at_3_floor"], 0.85)
            self.assertEqual(t["hit_at_3_target"], 0.90)
            self.assertNotIn("precision_min", t)


if __name__ == "__main__":
    unittest.main()
