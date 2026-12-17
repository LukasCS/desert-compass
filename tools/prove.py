"""Re-measures the accuracy number in the README: the Sun's direction from this app against Skyfield with the
JPL DE421 ephemeris, every hour of 2025 through 2030 (52,584 moments) over Iquique.

Usage: python tools/prove.py
Needs: pip install skyfield==1.55 skyfield-data==7.0.0
"""
import json
import pathlib
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from build_site import gradle_command  # noqa: E402

LAT, LON = -20.2141, -70.1524
README_LIMIT_DEG = 0.0105  # the README says: worst 0.010 degree (rounded to three decimals)


def main():
    with tempfile.TemporaryDirectory() as tmp:
        csv = pathlib.Path(tmp) / "reference.csv"
        days = 6 * 365 + 1  # 2025-01-01 to 2030-12-31 (2028 is a leap year)
        subprocess.run([sys.executable, str(ROOT / "tools/reference_sun.py"), str(csv), str(LAT), str(LON), "2025-01-01", str(days), "60"], check=True)
        proc = subprocess.run(gradle_command() + ["-q", "--console=plain", ":astro:proveSun", f"-Pcsv={csv}", f"-Plat={LAT}", f"-Plon={LON}"],
                              cwd=ROOT, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if proc.returncode != 0:
            print(proc.stdout, proc.stderr)
            sys.exit(1)
        line = [l for l in proc.stdout.splitlines() if l.startswith("{")][-1]
        result = json.loads(line)
    print(json.dumps(result, indent=2))
    ok = result["worstAngleDeg"] < README_LIMIT_DEG
    print(f"worst difference {result['worstAngleDeg']:.4f} degree over {result['moments']} moments: "
          + ("within" if ok else "NOT within") + f" {README_LIMIT_DEG} degree")
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
