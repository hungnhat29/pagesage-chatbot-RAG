"""Test US-19 (không mạng). Chạy: python -m unittest eval/scripts/test_eval_qa.py"""
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import eval_qa as eq  # noqa: E402

NF = "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình."


class AutoMetricsTest(unittest.TestCase):
    def test_s19_1(self):
        rows = [{"answerable": "true", "gold_section": "6.1"}, {"answerable": "true", "gold_section": "3.2"},
                {"answerable": "false", "gold_section": ""}, {"answerable": "false", "gold_section": ""}]
        res = [{"answer": "Stack là LIFO [6.1.1, tr. 227].", "citations": [{"section": "6.1.1", "role": "MAIN"},
                                                                          {"section": "2A-Stacks", "role": "SECONDARY"}]},
               {"answer": NF, "citations": []}, {"answer": NF, "citations": []}, {"answer": "Bịa.", "citations": []}]
        m = eq.auto_metrics(rows, res)
        self.assertEqual((m["abstain_correct"], m["abstain_total"]), (1, 2))
        self.assertEqual((m["false_refusal"], m["answerable_total"]), (1, 2))
        self.assertEqual((m["citation_correct"], m["citation_total"]), (1, 1))
        self.assertAlmostEqual(m["citation_precision"], 1.0)

    def test_citation_rule(self):
        self.assertTrue(eq.citation_ok("6.1", "6.1"))
        self.assertTrue(eq.citation_ok("6.1.2", "6.1"))   # mục con
        self.assertTrue(eq.citation_ok("6.1", "6.1.2"))   # mục cha trực tiếp
        self.assertFalse(eq.citation_ok("6", "6.1.2"))    # cha xa
        self.assertFalse(eq.citation_ok("6.2", "6.1"))
        self.assertFalse(eq.citation_ok("16.1", "6.1"))


class ResumeTest(unittest.TestCase):
    def test_resume_skips_answered_and_retries_failed(self):
        rows = [{"id": "Q1"}, {"id": "Q2"}, {"id": "Q3"}]
        done = {"Q1": {"id": "Q1", "status": 200}, "Q2": {"id": "Q2", "status": 429}}
        self.assertEqual([r["id"] for r in eq.pending(rows, done)], ["Q2", "Q3"])

    def test_partial_roundtrip(self):
        with tempfile.TemporaryDirectory() as d:
            p = pathlib.Path(d) / "partial.json"
            eq.save_partial(p, {"Q1": {"id": "Q1", "status": 200}})
            self.assertEqual(eq.load_partial(p)["Q1"]["status"], 200)
            self.assertEqual(eq.load_partial(pathlib.Path(d) / "khong-co.json"), {})


class ScoreTest(unittest.TestCase):
    def _csv(self, d, rows):
        p = pathlib.Path(d) / "g.csv"
        lines = ["id,answerable,grader_a,grader_b,final"] + [",".join(r) for r in rows]
        p.write_text("\n".join(lines) + "\n", encoding="utf-8")
        return p

    def test_s19_2_official_when_final_present(self):
        with tempfile.TemporaryDirectory() as d:
            p = self._csv(d, [("Q1", "true", "Đúng", "Đúng", "Đúng"), ("Q2", "true", "Đúng", "Sai", "Sai"),
                              ("Q3", "true", "Một phần", "Một phần", "Một phần"), ("Q4", "false", "", "", "")])
            s = eq.score(p)
            self.assertEqual((s["correct"], s["total"]), (1, 3))
            self.assertTrue(s["official"])
            self.assertAlmostEqual(s["agreement"], 2 / 3)

    def test_s19_2_preliminary_without_final(self):
        with tempfile.TemporaryDirectory() as d:
            p = self._csv(d, [("Q1", "true", "Đúng", "", ""), ("Q2", "true", "Sai", "", "")])
            s = eq.score(p)
            self.assertFalse(s["official"])
            self.assertEqual((s["correct"], s["total"]), (1, 2))
            self.assertIsNone(s["agreement"])


if __name__ == "__main__":
    unittest.main()
