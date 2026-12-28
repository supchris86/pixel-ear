/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.FitTest
import com.williamsfyi.pixelear.protocol.Fit
import com.williamsfyi.pixelear.protocol.Link
import com.williamsfyi.pixelear.ui.AboutScreen
import com.williamsfyi.pixelear.ui.ConnectionScreen
import com.williamsfyi.pixelear.ui.ControlsScreen
import com.williamsfyi.pixelear.ui.FindScreen
import com.williamsfyi.pixelear.ui.FitScreen
import com.williamsfyi.pixelear.ui.HomeScreen
import com.williamsfyi.pixelear.ui.PixelEarTheme
import com.williamsfyi.pixelear.ui.SoundScreen
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders each screen with demo earbuds to PNGs (CI attaches them to the build), when -Dpixelear.screens=true. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        assumeTrue(System.getProperty("pixelear.screens") == "true")
        rule.setContent { PixelEarTheme(dark = dark, dynamic = false) { androidx.compose.material3.Surface { content() } } }
        rule.waitForIdle()
        val dir = File(System.getProperty("pixelear.screensDir") ?: "build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun demo(): EarState { Ear.demo(); return Ear.state.value }

    @Test fun home() = shot("01-home") { HomeScreen(demo(), {}, {}) }
    @Test fun homeDark() = shot("02-home-dark", dark = true) { HomeScreen(demo(), {}, {}) }
    @Test fun disconnected() = shot("03-disconnected") { HomeScreen(EarState(link = Link.DISCONNECTED, error = "Your earbuds aren't connected. Take them out of the case."), {}, {}) }
    @Test fun sound() = shot("04-sound") { SoundScreen(demo().copy(eq = com.williamsfyi.pixelear.protocol.EqPreset.CUSTOM, ultraBass = true)) {} }
    @Test fun controls() = shot("05-controls") { ControlsScreen(demo()) {} }
    @Test fun find() = shot("06-find") { FindScreen(demo().copy(ringing = setOf(2))) {} }
    @Test fun fit() = shot("07-fit") { FitScreen(demo().copy(fitTest = FitTest(false, Fit.GOOD, Fit.POOR))) {} }
    @Test fun connection() = shot("08-connection") { ConnectionScreen(demo()) {} }
    @Test fun about() = shot("09-about", dark = true) { AboutScreen(demo()) {} }
}
