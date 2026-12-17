"""One command that builds Desert Compass and checks that it really works. Prints each check; exit code 0 means
every check passed.

  1. the unit tests pass (Meeus worked examples, a JPL-ephemeris table for Iquique, the sky drawing)
  2. the web page builds into site/ (Kotlin compiled to WebAssembly)
  3. the page runs in headless Chromium with no errors, at a fixed night over Iquique
  4. the Sun's altitude the page reports matches the reference (Skyfield, JPL DE421) for that moment
  5. hundreds of stars are drawn, and dragging the sky turns the view by the expected amount

Usage: python tools/see_it_run.py [--shots]   (--shots also saves the 1280x800 pictures in shots/)
Needs: Java 17 or newer; pip install playwright, then: python -m playwright install chromium
Set BROWSER_CHECK_PREFIX to run the browser step inside a container, for example "docker run ... image".
"""
import contextlib
import functools
import glob
import http.server
import json
import os
import pathlib
import re
import shlex
import socketserver
import subprocess
import sys
import threading

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import build_site  # noqa: E402

# Reference for the fixed night in tools/browser_check.py (2027-01-16 02:30 UTC over Iquique), from Skyfield 1.55
# with JPL DE421 (tools/reference_sun.py): true altitude of the Sun's centre, and sunrise and sunset that local day.
REFERENCE_SUN_ALT = -36.4088
REFERENCE_SUNRISE_MS = 1800008000916
REFERENCE_SUNSET_MS = 1800055588578

results = []


def check(name, ok, detail=""):
    results.append(ok)
    print(f"[{'PASS' if ok else 'FAIL'}] {name}" + (f": {detail}" if detail else ""), flush=True)
    return ok


@contextlib.contextmanager
def serve(directory):
    class Quiet(http.server.SimpleHTTPRequestHandler):
        extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, ".wasm": "application/wasm", ".mjs": "text/javascript"}

        def log_message(self, *args):
            pass

    handler = functools.partial(Quiet, directory=str(directory))
    with socketserver.TCPServer(("127.0.0.1", 0), handler) as httpd:
        t = threading.Thread(target=httpd.serve_forever, daemon=True)
        t.start()
        try:
            yield f"http://127.0.0.1:{httpd.server_address[1]}"
        finally:
            httpd.shutdown()


def unit_tests():
    code = build_site.run_gradle(":astro:jvmTest")
    total = failed = 0
    for f in glob.glob(str(ROOT / "astro/build/test-results/jvmTest/*.xml")):
        text = pathlib.Path(f).read_text(encoding="utf-8")
        m = re.search(r'tests="(\d+)"[^>]*failures="(\d+)"[^>]*errors="(\d+)"', text)
        total += int(m.group(1))
        failed += int(m.group(2)) + int(m.group(3))
    return check("unit tests", code == 0 and total > 0 and failed == 0, f"{total - failed} of {total} passed")


def browser(base, shots):
    prefix = shlex.split(os.environ.get("BROWSER_CHECK_PREFIX", ""))
    cmd = prefix + ([sys.executable] if not prefix else ["python3"]) + [str(ROOT / "tools/browser_check.py"), base]
    if shots:
        (ROOT / "shots").mkdir(exist_ok=True)
        cmd += ["--shots", str(ROOT / "shots")]
    proc = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if proc.returncode != 0:
        print(proc.stdout[-3000:], proc.stderr[-3000:])
        return None
    return json.loads(proc.stdout.strip().splitlines()[-1])


def main():
    shots = "--shots" in sys.argv
    if not unit_tests():
        sys.exit(1)
    built = build_site.build()
    wasm = ROOT / "site/desertcompass.wasm"
    check("site/ built", built and wasm.exists() and wasm.read_bytes()[:4] == b"\0asm",
          f"desertcompass.wasm {wasm.stat().st_size:,} bytes" if wasm.exists() else "no wasm file")
    with serve(ROOT / "site") as base:
        r = browser(base, shots)
    if not check("page runs in headless Chromium", r is not None and r["night"].get("ready") is True and not r["errors"],
                 "no errors" if r and not r["errors"] else (r or {}).get("errors", "browser step failed")):
        sys.exit(1)
    night, drag = r["night"], r["afterDrag"]
    check("Sun altitude matches the JPL-ephemeris reference", abs(night["sunAlt"] - REFERENCE_SUN_ALT) < 0.02,
          f"page {night['sunAlt']:.4f} deg, reference {REFERENCE_SUN_ALT} deg")
    check("sunrise and sunset match the reference", abs(night["sunriseMs"] - REFERENCE_SUNRISE_MS) < 30000 and abs(night["sunsetMs"] - REFERENCE_SUNSET_MS) < 30000,
          f"differences {(night['sunriseMs'] - REFERENCE_SUNRISE_MS) / 1000:+.0f} s and {(night['sunsetMs'] - REFERENCE_SUNSET_MS) / 1000:+.0f} s")
    check("stars above the horizon and drawn", night["starsAbove"] > 700 and night["starsDrawn"] > 250,
          f"{night['starsAbove']} above the horizon, {night['starsDrawn']} in view")
    expected_turn = -200 * night["fov"] / 1280
    turn = ((drag["viewAz"] - night["viewAz"] + 180) % 360) - 180
    check("dragging 200 px turns the view", abs(turn - expected_turn) < 1.0, f"turned {turn:+.1f} deg, expected {expected_turn:+.1f} deg")
    check("canvas is drawn, not blank", r["distinctColours"] > 20, f"{r['distinctColours']} distinct colours in a pixel sample")
    passed = sum(results)
    print(f"{passed} of {len(results)} checks passed")
    sys.exit(0 if all(results) else 1)


if __name__ == "__main__":
    main()
