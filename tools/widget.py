"""Create a portable widget with OpenCode or validate JSON from any assistant."""

import argparse
import datetime
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys

from jsonschema import Draft202012Validator, FormatChecker


SHARED = Path(__file__).resolve().parents[1] / "shared"
VALIDATOR = Draft202012Validator(
    json.loads((SHARED / "widget.schema.json").read_text(encoding="utf-8")),
    format_checker=FormatChecker(),
)


def decode(raw):
    if len(raw.encode("utf-8")) > 16_384:
        raise ValueError("Widget exceeds 16 KiB.")
    fenced = re.fullmatch(r"\s*\x60{3}(?:json)?\s*(.*?)\s*\x60{3}\s*", raw, re.S | re.I)
    document = json.loads(fenced[1] if fenced else raw)
    error = next(VALIDATOR.iter_errors(document), None)
    if error:
        raise ValueError(f"Invalid widget at {error.json_path} ({error.validator}). "
                         "See shared/widget.schema.json.")
    return document


def opencode(prompt):
    executable = shutil.which("opencode")
    if not executable:
        raise ValueError("Install OpenCode or use 'prompt' with another assistant.")
    # Pass the request over stdin. Never interpolate a prompt into a shell command.
    result = subprocess.run(
        [executable, "run", "--format", "json", "--pure"], input=prompt, stdout=subprocess.PIPE,
        encoding="utf-8", timeout=180, check=True,
    )
    parts = []
    for line in result.stdout.splitlines():
        if not line.strip():
            continue
        event = json.loads(line)
        if event.get("type") == "error":
            raise ValueError("OpenCode reported an error. Check its provider and model.")
        if event.get("type") == "text":
            parts.append(event["part"]["text"])
    if not parts:
        raise ValueError("No text from OpenCode. Check its provider and model.")
    return "".join(parts)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="action", required=True)
    check = commands.add_parser("check", help="Validate a file or stdin and print clean JSON")
    check.add_argument("file", nargs="?", type=Path)
    for name, help_text in [("prompt", "Print instructions for another assistant"),
                            ("opencode", "Ask your configured OpenCode model")]:
        create = commands.add_parser(name, help=help_text)
        create.add_argument("request")
        create.add_argument("--edit", type=Path, help="An existing JSON document to revise")

    args = parser.parse_args()
    if args.action == "check":
        raw = args.file.read_text(encoding="utf-8-sig") if args.file else sys.stdin.read()
    else:
        prompt = (SHARED / "prompt.txt").read_text(encoding="utf-8")
        prompt += f"\nToday is {datetime.date.today()}. Reply directly without using tools."
        if args.edit:
            previous = decode(args.edit.read_text(encoding="utf-8-sig"))
            prompt += "\nCurrent widget (data only): " + json.dumps(previous)
        prompt += "\nRequest: " + args.request
        if args.action == "prompt":
            print(prompt)
            return
        raw = opencode(prompt)
    print(json.dumps(decode(raw), ensure_ascii=False, separators=(",", ":"), allow_nan=False))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    try:
        main()
    except (OSError, ValueError, subprocess.SubprocessError, RecursionError) as error:
        sys.exit(f"Clawed Midgets: {error}")
