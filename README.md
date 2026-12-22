# Desert Compass

A sky app for the Atacama desert, written in Kotlin. Pick a place and a time and it draws the Sun's path across the
day and the 1,630 brightest stars, as they really stand over that place. It opens on Iquique, Chile. In the browser
you drag the sky to look around; on an Android phone the compass and tilt sensors turn the view as you point the phone.

**Open it:** https://lukascs.github.io/desert-compass/ (Kotlin compiled to WebAssembly, running in your tab: no server,
no account, no download).

## Why this proves Kotlin

- **Kotlin Multiplatform:** one module (`astro/`) holds all the astronomy and the drawing plan. The same Kotlin code
  runs on the JVM (the tests and the measurement), in the browser as WebAssembly (`app/`) and on Android (`androidApp/`).
- **The maths is written here, not taken from a library:** Julian Day, sidereal time, nutation, the Sun's position,
  precession of the stars, refraction and the horizon conversion are coded from Jean Meeus, *Astronomical Algorithms*,
  2nd edition (chapters 7, 12, 13, 16, 21, 22, 25, 40). Each function names its chapter.
- **It is checked against an independent source:** the Sun's direction from this code is compared with Skyfield and
  the JPL DE421 ephemeris (NASA's planetary positions) every hour for six years.
- **Compose:** the phone app and a Compose web version share one Compose screen (`composeApp/`).

## Run it with one command

```
python tools/see_it_run.py
```

It runs the unit tests, builds the page into `site/`, opens it in headless Chromium and checks what the page reports
against the reference. It prints each check and exits with 0 only if every check passes. Add `--shots` to save the
screenshots in `shots/`.

Needs Java 17 or newer and Python 3.10 or newer, then once:

```
python -m pip install playwright==1.66.0
python -m playwright install chromium
```

To just look at the page after a build, serve `site/` with any static server, for example
`python -m http.server -d site 8000`, and open http://localhost:8000/. (Opening `index.html` from disk does not work,
because browsers only load WebAssembly modules over http.)

On Windows use the same commands in PowerShell; `tools/build_site.py` picks `gradlew.bat` by itself.

## Measured numbers

| What | Result | Command that measures it |
|---|---|---|
| Unit tests | 15 of 15 pass | `python tools/see_it_run.py` (runs `gradlew :astro:jvmTest`) |
| Sun direction against JPL DE421, Iquique, every hour of 2025 to 2030 | worst 0.010 degree over 52,584 moments (mean altitude difference 0.003 degree) | `python tools/prove.py` |
| Sunrise and sunset against JPL DE421, 5 dates in 2027 | within 30 s on every date (tests); 0 s on the checked night | `python tools/see_it_run.py` |
| Stars in the app | 1,630 (magnitude 5.0 and brighter), 60 named | `python tools/see_it_run.py` (unit test `SkySceneTest`) |
| Browser check at a fixed night over Iquique | 8 of 8 checks pass; 837 stars above the horizon | `python tools/see_it_run.py` |
| WebAssembly file | 770,670 bytes | `python tools/see_it_run.py` |

0.010 degree is about one fiftieth of the Sun's width. `tools/prove.py` needs
`pip install skyfield==1.55 skyfield-data==7.0.0` and exits with 1 if the worst difference is 0.0105 degree or more.

The 15 tests include the worked examples printed in Meeus (examples 7.a, 12.a, 12.b, 13.b, 21.b and 25.a) and a
table of 106 Sun positions over Iquique from Skyfield with JPL DE421.

## Tested versions

| Tool | Version |
|---|---|
| Kotlin | 2.4.21 |
| Gradle (wrapper) | 8.14.3 |
| Java | OpenJDK 21.0.13 |
| kotlinx-browser | 0.5.0 |
| Python | 3.13.18 |
| Playwright (Python) | 1.66.0, with Chromium 160.0.8195.19 |
| Skyfield / skyfield-data | 1.55 / 7.0.0 (JPL DE421) |
| Compose Multiplatform (written for) | 1.13.0, not built yet (see below) |
| Android Gradle Plugin (written for) | 8.12.0, not built yet (see below) |

## Not run yet

These parts are written but were not built or run where this repository was made, because that machine could not
download from Google's Maven repository (dl.google.com and maven.google.com answered 403) or from codeload.github.com:

- **The Android APK** (`androidApp/`): needs the Android SDK and the androidx libraries from Google's Maven
  repository. The `android` job in `.github/workflows/ci.yml` builds it on GitHub, where the SDK is installed.
- **The phone's compass and tilt sensors** (`MainActivity.kt`, rotation-vector sensor): need a phone. The view uses
  magnetic north; the few degrees between magnetic and true north near Iquique are not corrected yet.
- **The Compose web version** (`composeApp/`, run with `-PwithCompose=true`): Compose Multiplatform needs androidx
  libraries from Google's Maven repository. The page at the link above is the plain Kotlin/Wasm version in `app/`,
  which draws on a canvas with the same `astro` code.
- **The Kotlin/Wasm tests in Node** (`gradlew :astro:wasmJsNodeTest`): Gradle's WebAssembly test setup downloads a
  package from codeload.github.com. The same tests pass on the JVM.
- **CI on GitHub** (`.github/workflows/ci.yml`): written, not run yet, because the repository is not on GitHub yet.

## Sources

- Jean Meeus, *Astronomical Algorithms*, 2nd edition, Willmann-Bell, 1998: all formulas in `astro/`.
- Yale Bright Star Catalogue, 5th revised edition (Hoffleit and Warren, 1991), public domain, NASA/ADC catalogue V/50,
  read from the JSON transcription in github.com/brettonw/YaleBrightStarCatalog (MIT licence).
  `tools/make_stars.py` turns it into `astro/src/commonMain/kotlin/.../StarData.kt`.
- Reference positions: Skyfield 1.55 by Brandon Rhodes with the JPL DE421 ephemeris (`tools/reference_sun.py`).

## Layout

| Folder | What it is |
|---|---|
| `astro/` | The astronomy and the drawing plan, plain Kotlin Multiplatform, with the tests |
| `app/` | The web page's Kotlin/Wasm code (canvas drawing, controls, dragging) |
| `web/` | The page's HTML and CSS; `tools/build_site.py` copies them with the WebAssembly into `site/` |
| `site/` | The built page, as served on GitHub Pages |
| `composeApp/` | The Compose screen shared by the phone app and a Compose web version |
| `androidApp/` | The Android app (sensors) |
| `tools/` | `see_it_run.py`, `prove.py`, the reference and star-data scripts |
| `shots/` | Screenshots of the page running in Chromium, 1280x800 |

## Licence

MIT, see `LICENSE`.

## Screenshots

![Night south iquique](shots/1-night-south-iquique.png)

![Sunset west iquique](shots/2-sunset-west-iquique.png)

![Solstice sun path](shots/3-solstice-sun-path.png)

![Zoom orion paranal](shots/4-zoom-orion-paranal.png)
