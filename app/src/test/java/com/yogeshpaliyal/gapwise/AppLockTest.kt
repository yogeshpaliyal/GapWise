package com.yogeshpaliyal.gapwise

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.yogeshpaliyal.gapwise.lock.AppLock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AppLockTest {
    private val app get() = ApplicationProvider.getApplicationContext<GapwiseApp>()

    private fun secure(on: Boolean) {
        shadowOf(app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).setIsDeviceSecure(on)
    }

    @Test
    fun locksOnStartOnlyWhenOnAndThePhoneHasALock() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        app.prefs.appLock = false
        secure(true)
        AppLock.onStart(activity)
        assertFalse(AppLock.locked.value)

        app.prefs.appLock = true
        secure(false)
        AppLock.onStart(activity)
        assertFalse("no screen lock on the phone: never lock people out", AppLock.locked.value)

        secure(true)
        AppLock.onStart(activity)
        assertTrue(AppLock.locked.value)
    }

    @Test
    fun comingBackSoonStaysUnlockedWithAGracePeriod() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        app.prefs.appLock = true
        app.prefs.lockAfterMs = 60_000L
        secure(true)
        AppLock.locked.value = false
        AppLock.onStop(activity)
        AppLock.onStart(activity)
        assertFalse(AppLock.locked.value)
    }
}
