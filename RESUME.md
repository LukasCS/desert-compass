Desert Compass - a sky app that shows the Sun's path and the brightest stars for any place and time | Kotlin Multiplatform, Kotlin/Wasm, Compose, Android

- Implemented the Sun, sidereal time, precession and refraction formulas from Meeus in Kotlin Multiplatform and measured them against the JPL DE421 ephemeris: worst 0.010 degree over 52,584 hourly positions.
- Compiled the same Kotlin code to WebAssembly for a browser page that draws 1,630 catalogue stars and passes 8 of 8 automated checks in headless Chromium.
- Wrote 15 unit tests, including the worked examples printed in Meeus and a 106-point ephemeris table for Iquique.

Skills: Kotlin, Kotlin Multiplatform, Kotlin/Wasm, Gradle, Jetpack Compose, Android sensors, numerical astronomy, Python, Playwright, GitHub Actions
