"""Test US-17 (không gọi mạng): định dạng gold, công thức chỉ số, κ, khóa ngưỡng.

Chạy: python -m unittest eval/scripts/test_eval_align.py  (từ thư mục gốc repo)
"""
import pathlib
import sys
import tempfile
import unittest

# run_alignment in tiến độ tiếng Việt; khi stdout bị pipe trên Windows (cp125x) thì lỗi UnicodeEncodeError.
sys.stdout.reconfigure(encoding="utf-8")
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


class _FakeApi:
    """Máy chủ HTTP giả tại chỗ: môn 5 có giáo trình READY và bộ d.ppt; đối chiếu RUNNING 1 lần rồi DONE (hoặc FAILED)."""

    def __init__(self, fail=False):
        import http.server
        import threading
        state = {"gets": 0}

        class H(http.server.BaseHTTPRequestHandler):
            def log_message(self, *a):
                pass

            def _send(self, obj, code=200):
                body = __import__("json").dumps(obj).encode()
                self.send_response(code)
                self.send_header("content-type", "application/json")
                self.end_headers()
                self.wfile.write(body)

            def do_GET(self):
                if self.path == "/api/courses/5":
                    return self._send({"mainDocument": {"status": "READY"},
                                       "secondaryDocuments": [{"id": 9, "filename": "d.ppt", "status": "READY"}]})
                state["gets"] += 1
                if state["gets"] == 1:
                    return self._send({"status": "RUNNING", "progress": 40, "slides": []})
                if fail:
                    return self._send({"status": "FAILED", "progress": 40, "error": "Có lỗi khi đối chiếu.", "slides": []})
                return self._send({"status": "DONE", "progress": 100, "slides": [
                    {"number": 1, "label": "IN_BOOK", "content": True, "suggestions": [{"number": "6.1"}]}]})

            def do_POST(self):
                state["gets"] = 0
                return self._send({"jobId": 1}, 202)

        self.server = http.server.HTTPServer(("127.0.0.1", 0), H)
        self.base = f"http://127.0.0.1:{self.server.server_port}"
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    def close(self):
        self.server.shutdown()


class RunTest(unittest.TestCase):
    def test_s17_l_progress_then_done(self):
        api = _FakeApi()
        try:
            import io
            import contextlib
            buf = io.StringIO()
            with contextlib.redirect_stdout(buf):
                ea.time.sleep = lambda s: None
                res = ea.run_alignment(api.base, 9, "d.ppt", "hybrid")
            self.assertEqual(res["status"], "DONE")
            self.assertIn("Đang đối chiếu d.ppt [hybrid]… 40%", buf.getvalue())
        finally:
            api.close()

    def test_s17_x_failed_job_stops_with_reason(self):
        api = _FakeApi(fail=True)
        try:
            ea.time.sleep = lambda s: None
            with self.assertRaises(ea.EvalError) as cm:
                ea.run_alignment(api.base, 9, "d.ppt", "hybrid")
            self.assertIn("Có lỗi khi đối chiếu.", str(cm.exception))
        finally:
            api.close()

    def test_s17_x_unreachable_api_writes_nothing(self):
        with tempfile.TemporaryDirectory() as d:
            th = pathlib.Path(d) / "t.yaml"
            th.write_text('locked_on: "2026-12-06"\nalign:\n  hit_at_3_floor: 0.85\n  hit_at_3_target: 0.9\n', encoding="utf-8")
            out = pathlib.Path(d) / "out"
            argv = sys.argv
            sys.argv = ["eval_align.py", "--base", "http://127.0.0.1:9", "--course", "5", "--thresholds", str(th), "--out", str(out)]
            try:
                with self.assertRaises(SystemExit) as cm:
                    ea.main()
                self.assertEqual(cm.exception.code, 2)
            finally:
                sys.argv = argv
            self.assertFalse(out.exists() and any(out.iterdir()))


if __name__ == "__main__":
    unittest.main()
