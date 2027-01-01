package com.arnavdugad.fit.core.designsystem

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.emoji2.text.EmojiCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class PictureTest {
    /** A widget is drawn while the first screen is being put together. Only the first run in a process can fail. */
    @Test
    fun drawingBesideAStartingScreenIsSafe() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(EmojiCompat.isConfigured() && EmojiCompat.get().loadState != EmojiCompat.LOAD_STATE_SUCCEEDED)
        val screen = Snapshot.takeMutableSnapshot()
        thread {
            Pictures(context).draw(DpSize(100.dp, 50.dp), dark = true) { place(text("8,519", type.titleLarge, 200f), colors.onSurface, 0f, 200f, 0f) }
        }.join()
        val width = screen.enter {
            TextMeasurer(createFontFamilyResolver(context), LocaleList("en"), Density(1f), LayoutDirection.Ltr).measure("8,519", FitTypography.titleLarge).size.width
        }
        screen.dispose()
        assertTrue(width > 0)
    }
}
