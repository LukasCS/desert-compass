package cl.lukascs.desertcompass.compose

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document

/** Compose Multiplatform for the web: the same screen as the Android app, drawn by Compose in a canvas. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        DesertCompassScreen()
    }
}
