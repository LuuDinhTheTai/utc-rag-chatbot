import copy
import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from build_unipath_seed import DATASET, RAW, SEED, normalize, render_seed


class DatasetTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.raw = json.loads(RAW.read_text(encoding="utf-8"))

    def test_committed_dataset_and_sql_are_reproducible(self):
        dataset = normalize(self.raw)
        self.assertEqual(dataset, json.loads(DATASET.read_text(encoding="utf-8")))
        self.assertEqual(render_seed(dataset), SEED.read_text(encoding="utf-8"))

    def test_all_variants_are_preserved(self):
        codes = {p["code"] for p in normalize(self.raw)["programs"]}
        self.assertEqual(len(codes), 54)
        self.assertTrue({"7480201", "7480201 QT", "7520216- GTTM", "7580205 QT3"} <= codes)

    def test_partial_and_duplicate_crawls_are_rejected(self):
        partial = copy.deepcopy(self.raw)
        partial["records"].pop()
        with self.assertRaisesRegex(ValueError, "54"):
            normalize(partial)
        duplicate = copy.deepcopy(self.raw)
        duplicate["records"][-1] = duplicate["records"][0]
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            normalize(duplicate)

    def test_missing_tuition_and_aggregate_cutoff_are_not_invented(self):
        programs = {p["code"]: p for p in normalize(self.raw)["programs"]}
        self.assertIsNone(programs["7480201 QT"]["tuition_min_vnd"])
        self.assertEqual(programs["7480201"]["tuition_min_vnd"], 17_000_000)
        cutoff = programs["7520216"]["metadata"]["displayed_cutoff"]
        self.assertEqual(cutoff["score"], 26.5)
        self.assertEqual(cutoff["combination_codes"], ["A00", "A01", "X06"])
        self.assertNotEqual(cutoff["combination_codes"], programs["7520216"]["combination_codes"])


if __name__ == "__main__":
    unittest.main()
