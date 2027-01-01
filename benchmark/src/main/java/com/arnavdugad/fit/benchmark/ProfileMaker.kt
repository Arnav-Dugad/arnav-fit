package com.arnavdugad.fit.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Not a test: records which code the app needs, so that Android compiles it before the first start.
 * The app must be past its welcome and have steps to show. `scripts/profile.ps1` does all of it.
 */
@RunWith(AndroidJUnit4::class)
class ProfileMaker {
    @get:Rule val rule = BaselineProfileRule()

    private fun onlyWhenAsked() = assumeTrue(InstrumentationRegistry.getArguments().getString("profile") == "yes")

    @Test
    fun start() {
        onlyWhenAsked()
        rule.collect(PACKAGE, includeInStartupProfile = true) {
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.text("You")), WAIT_MS)
        }
    }

    @Test
    fun use() {
        onlyWhenAsked()
        rule.collect(PACKAGE) {
            pressHome()
            startActivityAndWait()
            val page = checkNotNull(device.wait(Until.findObject(By.scrollable(true)), WAIT_MS))
            page.fling(Direction.DOWN)
            checkNotNull(device.wait(Until.findObject(By.text("Daily goal")), WAIT_MS)).click()
            for (span in listOf("Day", "Month", "Week")) {
                checkNotNull(device.wait(Until.findObject(By.text(span)), WAIT_MS)).click()
                device.waitForIdle()
            }
            device.pressBack()
            checkNotNull(device.wait(Until.findObject(By.desc("You")), WAIT_MS)).click()
            checkNotNull(device.wait(Until.findObject(By.text("Your Ribbon")), WAIT_MS)).click()
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()
        }
    }

    private companion object {
        const val PACKAGE = "com.arnavdugad.fit"
        const val WAIT_MS = 5_000L
    }
}
