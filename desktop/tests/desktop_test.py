"""Exercise the real Windows WebView2 app with a loopback Chat Completions fixture."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import subprocess
import threading

ROOT = Path(__file__).resolve().parents[1]
exe = ROOT / "bin/Debug/net10.0-windows/win-x64/ClawedMidgets.exe"
output = ROOT / "tests/output"
output.mkdir(exist_ok=True)
calls = []


class Fixture(BaseHTTPRequestHandler):
    def do_POST(self):
        assert self.path == "/v1/chat/completions"
        assert self.headers["Authorization"] == "Bearer fixture-only"
        assert "fixture-only" not in (body := self.rfile.read(int(self.headers["Content-Length"])).decode())
        request = json.loads(body)
        assert request["model"] == "fixture"
        system, user = request["messages"]
        assert system["role"] == "system" and "useful, reversible details" in system["content"]
        assert user["role"] == "user"
        prompt = user["content"]
        assert json.loads(prompt)["request"] in {"Change the goal to 17", "Explain the change", "Simulate invalid data", "Simulate rate limit"}
        current = json.loads(prompt)["current"]
        assert current["title"] == "Water tracker" and current["blocks"][0]["goal"] == (17 if calls else 12)
        calls.append(self.path)
        if "Simulate rate limit" in prompt:
            self.send_error(429)
            return
        if "Simulate invalid data" in prompt:
            text = '{"reply":"Bad output","widget":{"version":0}}'
        elif "Explain the change" in prompt:
            assert "Change the goal to 17" in prompt
            text = '{"reply":"You changed the goal.","widget":null}'
        else:
            water = json.loads((ROOT.parent / "shared/examples/water.json").read_text())
            water["title"] = "Water tracker"
            water["blocks"][0]["goal"] = 17
            text = json.dumps({"reply":"The goal is now 17.", "widget": water})
        self.send_response(200)
        self.send_header("Content-Type","application/json")
        self.end_headers()
        self.wfile.write(json.dumps({"choices":[{"message":{"content":text}}]}).encode())


files = ["smoke-result.txt", "smoke-error.txt", "smoke.png"]
for file in files:
    (ROOT / file).unlink(missing_ok=True)
with ThreadingHTTPServer(("127.0.0.1", 0), Fixture) as server:
    threading.Thread(target=server.serve_forever, daemon=True).start()
    for motion in ("reduce", "no-preference"):
        calls.clear()
        env = dict(os.environ, CM_TEST_MOTION=motion, CM_TEST_URL=f"http://127.0.0.1:{server.server_port}/v1/chat/completions")
        app = subprocess.run([exe, "--smoke-test"], cwd=ROOT, env=env, timeout=75)
        if app.returncode != 0 or len(calls) != 4:
            break
        if motion == "reduce":
            (ROOT / "smoke.png").replace(output / "transfer.png")
        print("Passed", motion)
    server.shutdown()
for file in files:
    if (ROOT / file).exists():
        (ROOT / file).replace(output / file)
        if file.endswith(".txt"):
            print((output / file).read_text(encoding="utf-8"))
assert app.returncode == 0 and len(calls) == 4, (app.returncode, len(calls))
print("Passed WebView, chat, local workspace, credentials, HTTP and widget round-trip checks.")
