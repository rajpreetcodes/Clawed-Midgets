import json
import unittest
from unittest.mock import patch
from types import SimpleNamespace

import widget


class Contract(unittest.TestCase):
    def setUp(self):
        self.water = json.loads((widget.SHARED / "examples/water.json").read_text())

    def test_all_examples(self):
        widget.VALIDATOR.check_schema(widget.VALIDATOR.schema)
        for path in (widget.SHARED / "examples").glob("*.json"):
            with self.subTest(path=path):
                raw = path.read_text(encoding="utf-8")
                self.assertEqual(widget.decode(raw), json.loads(raw))

    def test_celebration_setting(self):
        for choice in [True, False]:
            doc = dict(self.water, celebrate=choice)
            self.assertEqual(widget.decode(json.dumps(doc)), doc)
        for invalid in [1, "false", None]:
            with self.assertRaises(ValueError):
                widget.decode(json.dumps(dict(self.water, celebrate=invalid)))

    def test_bounds_and_permissions(self):
        def with_block(**kw):
            return dict(self.water, blocks=[dict(label="A", **kw)])

        feed = {"type": "feed", "label": "News"}
        for doc in [
            dict(self.water, version=2), dict(self.water, blocks=[]),
            dict(self.water, title=" "), dict(self.water, blocks=[feed, feed]),
            dict(self.water, blocks=self.water["blocks"] * 9),
            dict(self.water, key="secret"), dict(self.water, theme="green"),
            with_block(type="feed", url="https://example.org"),
            with_block(type="chart", values=[1]),
            with_block(type="counter", goal=1, value=True),
            with_block(type="counter", goal=0, value=1),
            with_block(type="check", checked="true"),
            with_block(type="countdown", date="2027-02-29"),
            with_block(type="text", text="a" * 241),
        ]:
            with self.subTest(doc=doc), self.assertRaises(ValueError):
                widget.decode(json.dumps(doc))
        with self.assertRaises(ValueError):
            widget.decode(" " * 16384 + json.dumps(self.water))

    @patch("widget.shutil.which", return_value="opencode")
    @patch("widget.subprocess.run")
    def test_opencode(self, run, which):
        raw = json.dumps(self.water)
        run.return_value = SimpleNamespace(stdout="\n".join(json.dumps(e) for e in [
            {"type": "step_start"}, {"type": "text", "part": {"text": "\x60\x60\x60json\n"+raw}},
            {"type": "text", "part": {"text": "\n\x60\x60\x60"}}, {"type": "step_finish"}
        ]))
        self.assertEqual(widget.decode(widget.opencode("My request")), self.water)
        args, kwargs = run.call_args
        self.assertEqual(args[0], ["opencode", "run", "--format", "json", "--pure"])
        self.assertEqual(kwargs["input"], "My request")
        run.return_value = SimpleNamespace(stdout='{"type":"error"}')
        with self.assertRaises(ValueError):
            widget.opencode("My request")

    def test_bad_output(self):
        for raw in ["", "I made a widget", "[]", "{}{}", "null", '{"version":NaN}']:
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                widget.decode(raw)


if __name__ == "__main__":
    unittest.main()
