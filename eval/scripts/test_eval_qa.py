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



# ---------------- US-25 S-25-19: chế độ thiếu vector ----------------
import vector_mode as vm  # noqa: E402
from unittest import mock  # noqa: E402

TH_YAML = """locked_on: "2026-12-06"
qa:
  correct_min: "30/40"
qa_no_vector:       # US-25
  gold: eval/gold/qa.csv
  citation_precision_min: 0.70
  false_refusal_max: "10/40"
  abstain_min: "6/10"        # chỉ báo
  correct_min: "24/40"
"""


def _chunk(i, ord_, prio, status="DONE"):
    return {"id": i, "ord": ord_, "embed_priority": prio, "embed_status": status}


class VectorModeTest(unittest.TestCase):
    def test_s25_19_select_kept_by_priority_then_ord(self):
        chunks = [_chunk(1, 0, 0), _chunk(2, 1, 0), _chunk(3, 2, 10), _chunk(4, 3, 0, "SKIPPED"), _chunk(5, 4, 10),
                  _chunk(6, 5, 0), _chunk(7, 6, 0), _chunk(8, 7, 0), _chunk(9, 8, 0), _chunk(10, 9, 0), _chunk(11, 10, 0)]
        # 10 đoạn đủ điều kiện (bỏ SKIPPED) → giữ ceil(30·10/100) = 3: ưu tiên cao trước (ord 2, 4), rồi ord nhỏ nhất
        self.assertEqual(vm.select_kept(chunks, 30), [3, 5, 1])
        self.assertEqual(vm.select_kept(chunks, 0), [])
        self.assertEqual(len(vm.select_kept(chunks[:7], 30)), 2)  # 6 đủ điều kiện → ceil(1,8) = 2

    def test_s25_19_mode_key(self):
        self.assertEqual(vm.threshold_key("none"), "qa_no_vector")
        self.assertEqual(vm.threshold_key("30"), "qa_partial_30")
        with self.assertRaises(vm.EvalError):
            vm.threshold_key("50")

    def test_s25_19_reads_block_from_yaml(self):
        with tempfile.TemporaryDirectory() as d:
            p = pathlib.Path(d) / "t.yaml"
            p.write_text(TH_YAML, encoding="utf-8")
            th = vm.load_thresholds(p, "none")
            self.assertEqual(th["citation_precision_min"], 0.70)
            self.assertEqual(th["false_refusal_max"], "10/40")
            self.assertEqual(th["abstain_min"], "6/10")
            self.assertEqual(th["correct_min"], "24/40")
            with self.assertRaisesRegex(vm.EvalError, "qa_partial_30"):
                vm.load_thresholds(p, "30")

    def test_s25_19_missing_key_stops_before_api(self):
        with tempfile.TemporaryDirectory() as d:
            p = pathlib.Path(d) / "t.yaml"
            p.write_text(TH_YAML, encoding="utf-8")
            argv = ["eval_qa.py", "--course", "5", "--vector-mode", "30", "--thresholds", str(p), "--out", d]
            with mock.patch.object(vm, "prepare") as prep, mock.patch.object(eq.qa_live, "post") as post,                     mock.patch.object(sys, "argv", argv):
                with self.assertRaises(SystemExit):
                    eq.main()
            prep.assert_not_called()
            post.assert_not_called()

    def test_s25_19_compare_with_thresholds(self):
        th = {"citation_precision_min": 0.70, "false_refusal_max": "10/40", "abstain_min": "6/10", "correct_min": "24/40"}
        auto = {"citation_precision": 0.75, "false_refusal": 11, "answerable_total": 40, "abstain_correct": 6,
                "abstain_total": 10}
        c = vm.compare(auto, th)
        self.assertEqual(c["citation_precision"]["verdict"], "PASS")
        self.assertEqual(c["false_refusal"]["verdict"], "FAIL")
        self.assertEqual(c["abstain"]["verdict"], "PASS")
        self.assertEqual(c["correct"]["verdict"], "PENDING")  # cần chấm tay

    def test_s25_19_sql_keeps_selected_and_pauses_job(self):
        sql = vm.reset_sql(77, [3, 5])
        self.assertIn("embedding = null", sql)
        self.assertIn("embed_status = 'PENDING'", sql)
        self.assertIn("document_id = 77", sql)
        self.assertIn("embed_status <> 'SKIPPED'", sql)
        self.assertIn("array[3,5]::bigint[]", sql)
        self.assertIn("resume_at = '2099-01-01'", sql)
        self.assertIn("status = 'PARTIAL'", sql)
        self.assertIn("array[]::bigint[]", vm.reset_sql(77, []))


class VectorModeResumeTest(unittest.TestCase):
    def test_s25_19_reuses_prepared_copy(self):
        courses = [{"id": 5, "name": "CTDL&GT Java", "mainDocument": {"id": 4, "status": "READY"}},
                   {"id": 23, "name": "eval-novec-0", "mainDocument": {"id": 30, "status": "PARTIAL"}},
                   {"id": 24, "name": "eval-novec-30", "mainDocument": {"id": 31, "status": "PROCESSING"}}]
        self.assertEqual(vm.find_prepared(courses, 0), (23, 30))
        self.assertIsNone(vm.find_prepared(courses, 30))   # chưa chuẩn bị xong → làm lại
        self.assertIsNone(vm.find_prepared(courses[:1], 0))

    def test_timeout_recorded_and_run_continues(self):
        rows = [{"id": "Q1", "question": "a", "answerable": "true", "gold_section": "6.1", "short_answer": ""},
                {"id": "Q2", "question": "b", "answerable": "true", "gold_section": "6.1", "short_answer": ""}]
        with tempfile.TemporaryDirectory() as d:
            gold = pathlib.Path(d) / "g.csv"
            gold.write_text("id,question,answerable,gold_section,short_answer\nQ1,a,true,6.1,\nQ2,b,true,6.1,\n",
                            encoding="utf-8")
            ok = (200, {"answer": "x [6.1, tr. 1]", "citations": []}, 1.0)
            with mock.patch.object(eq.qa_live, "post", side_effect=[TimeoutError("timed out"), ok]),                     mock.patch.object(eq.time, "sleep"), mock.patch("builtins.print"):
                eq.run("http://x", 1, gold, d, 0, suffix="_t")
            done = eq.load_partial(pathlib.Path(d) / "partial_t.json")
            self.assertEqual(done["Q1"]["status"], 0)
            self.assertEqual(done["Q2"]["status"], 200)
            self.assertEqual([r["id"] for r in eq.pending(rows, done)], ["Q1"])


if __name__ == "__main__":
    unittest.main()
