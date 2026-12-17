"""Opens the built page in headless Chromium (Playwright) and prints what it reports, as JSON on the last line.

Usage: python tools/browser_check.py BASE_URL [--shots DIR]
Needs: pip install playwright, then: python -m playwright install chromium
"""
import json
import sys

from playwright.sync_api import sync_playwright

# A fixed night over Iquique: 2027-01-15 23:30 local time (UTC-3), looking south.
NIGHT = "t=2027-01-16T02:30:00Z&lat=-20.2141&lon=-70.1524&tz=-180&az=180&alt=40&fov=110"
SHOTS = [
    ("1-night-south-iquique.png", NIGHT),
    ("2-sunset-west-iquique.png", "t=2027-01-15T22:45:00Z&lat=-20.2141&lon=-70.1524&tz=-180&az=250&alt=20&fov=120"),
    ("3-solstice-sun-path.png", "t=2027-12-21T15:00:00Z&lat=-20.2141&lon=-70.1524&tz=-180&az=90&alt=55&fov=150"),
    ("4-zoom-orion-paranal.png", "t=2027-01-16T02:30:00Z&lat=-24.6272&lon=-70.4042&tz=-180&az=330&alt=45&fov=45"),
]


def state(page):
    page.wait_for_function("() => { const s = document.getElementById('state').textContent; return s && JSON.parse(s).ready !== undefined; }", timeout=30000)
    return json.loads(page.locator("#state").text_content())


def main():
    base = sys.argv[1].rstrip("/")
    shots = sys.argv[sys.argv.index("--shots") + 1] if "--shots" in sys.argv else None
    out = {}
    with sync_playwright() as p:
        browser = p.chromium.launch()
        page = browser.new_page(viewport={"width": 1280, "height": 800})
        errors = []
        page.on("pageerror", lambda e: errors.append(str(e)))
        page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
        page.goto(f"{base}/index.html?{NIGHT}")
        out["night"] = state(page)
        # Drag the sky 200 px to the right in the middle of the screen (away from the panel).
        page.mouse.move(900, 400)
        page.mouse.down()
        page.mouse.move(1000, 400, steps=5)
        page.mouse.move(1100, 400, steps=5)
        page.mouse.up()
        page.wait_for_timeout(300)
        out["afterDrag"] = state(page)
        png = page.screenshot()
        out["screenshotBytes"] = len(png)
        out["distinctColours"] = len(set(page.evaluate(
            "() => { const c = document.getElementById('sky'); const x = c.getContext('2d').getImageData(0, 0, c.width, c.height).data;"
            " const s = new Set(); for (let i = 0; i < x.length; i += 4 * 97) s.add(x[i] << 16 | x[i+1] << 8 | x[i+2]); return [...s]; }")))
        if shots:
            for name, query in SHOTS:
                page.goto(f"{base}/index.html?{query}")
                state(page)
                page.wait_for_timeout(200)
                page.screenshot(path=f"{shots}/{name}")
        out["errors"] = errors
        browser.close()
    print(json.dumps(out))


if __name__ == "__main__":
    main()
