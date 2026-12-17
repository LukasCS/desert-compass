"""Builds the static GitHub Pages page into site/: compiles the Kotlin/Wasm program and copies it next to the
hand-written page in web/. No server is needed to view the result; any static host works.

Usage: python tools/build_site.py
"""
import os
import pathlib
import shutil
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
COMPILED = ROOT / "app/build/compileSync/wasmJs/main/productionExecutable/kotlin"


def gradle_command():
    """The Gradle wrapper of this repository (gradlew.bat on Windows), or a Gradle found on PATH."""
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    if wrapper.exists():
        return [str(wrapper)]
    found = shutil.which("gradle")
    if found:
        return [found]
    sys.exit("Neither the Gradle wrapper nor a gradle command was found.")


def run_gradle(*tasks):
    cmd = gradle_command() + ["--console=plain", "-q", *tasks]
    env = dict(os.environ, JAVA_TOOL_OPTIONS=os.environ.get("JAVA_TOOL_OPTIONS", "") + " -Dfile.encoding=UTF-8")
    proc = subprocess.run(cmd, cwd=ROOT, env=env, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if proc.returncode != 0:
        print(proc.stdout[-4000:], proc.stderr[-4000:], sep="\n")
    return proc.returncode


def build():
    if run_gradle(":app:wasmJsProductionExecutableCompileSync") != 0:
        return False
    if SITE.exists():
        shutil.rmtree(SITE)
    shutil.copytree(ROOT / "web", SITE)
    for f in COMPILED.iterdir():
        if f.suffix in (".wasm", ".mjs"):
            shutil.copy2(f, SITE / f.name)
    (SITE / ".nojekyll").write_text("", encoding="utf-8")
    return True


if __name__ == "__main__":
    ok = build()
    print("site/ built" if ok else "site/ build failed")
    sys.exit(0 if ok else 1)
