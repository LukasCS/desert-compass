"""Writes astro/src/commonMain/kotlin/cl/lukascs/desertcompass/astro/StarData.kt from the Yale Bright Star Catalogue.

Source: Bright Star Catalogue, 5th Revised Ed. (Hoffleit and Warren, 1991), NASA Astronomical Data Center
catalogue V/50, public domain. The script reads the JSON transcription bsc5.json from
https://github.com/brettonw/YaleBrightStarCatalog (MIT licence for the transcription).

Usage: python tools/make_stars.py path/to/bsc5.json [max_magnitude]
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "astro/src/commonMain/kotlin/cl/lukascs/desertcompass/astro/StarData.kt"
CHUNK_LINES = 300  # keeps each Kotlin string constant far below the JVM limit of 65535 bytes


def parse_ra(text):
    m = re.match(r"(\d+)h (\d+)m ([\d.]+)s", text)
    h, mi, s = int(m.group(1)), int(m.group(2)), float(m.group(3))
    return 15.0 * (h + mi / 60 + s / 3600)


def parse_dec(text):
    m = re.match(r"([+-])(\d+)° (\d+)′ (\d+)″", text)
    v = int(m.group(2)) + int(m.group(3)) / 60 + int(m.group(4)) / 3600
    return -v if m.group(1) == "-" else v


def proper_name(star):
    for note in star.get("Notes", []):
        if note.get("Category") == "Star names":
            first = note["Remark"].split(";")[0].strip().rstrip(".")
            if first.isupper():
                return first.title()
    return ""


def main():
    src = pathlib.Path(sys.argv[1])
    max_mag = float(sys.argv[2]) if len(sys.argv) > 2 else 5.0
    stars = json.loads(src.read_text(encoding="utf-8"))
    lines = []
    for s in stars:
        if "Vmag" not in s or "RA" not in s:
            continue
        v = float(s["Vmag"])
        if v > max_mag:
            continue
        ra = parse_ra(s["RA"])
        dec = parse_dec(s["Dec"])
        pm_ra = float(s.get("pmRA", "0") or 0)
        pm_dec = float(s.get("pmDE", "0") or 0)
        bv = float(s.get("B-V", "0.6") or 0.6)
        name = proper_name(s) if v <= 2.6 else ""
        lines.append(f"{int(s['HR'])}|{ra:.5f}|{dec:.5f}|{pm_ra:+.3f}|{pm_dec:+.3f}|{v:.2f}|{bv:+.2f}|{name}")
    chunks = [lines[i:i + CHUNK_LINES] for i in range(0, len(lines), CHUNK_LINES)]
    out = [
        "package cl.lukascs.desertcompass.astro",
        "",
        "// Made by tools/make_stars.py from the Yale Bright Star Catalogue, 5th revised edition (public domain).",
        f"// {len(lines)} stars of magnitude {max_mag} or brighter. Fields: HR|RA deg|Dec deg|pmRA*cosDec \"/yr|pmDec \"/yr|V|B-V|name",
        "internal object StarData {",
        "    val chunks: List<String> = listOf(",
    ]
    for c in chunks:
        out.append('        """')
        out.extend(c)
        out.append('""",')
    out += ["    )", "}", ""]
    OUT.write_text("\n".join(out), encoding="utf-8", newline="\n")
    print(f"wrote {OUT.relative_to(ROOT)}: {len(lines)} stars, {sum(1 for l in lines if not l.endswith('|'))} named")


if __name__ == "__main__":
    main()
