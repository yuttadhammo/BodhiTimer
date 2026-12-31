package org.yuttadhammo.BodhiTimer

import android.media.AudioManager
import android.os.SystemClock
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.yuttadhammo.BodhiTimer.Util.Settings

class StartBellTest {
    @Test
    fun zeroPreparationPlaysTheStartBellBeforeTheFinishAlarm() {
        val app = BodhiApp.applicationContext()
        val audio = app.getSystemService(AudioManager::class.java)
        assumeFalse("Another app is playing audio", audio.isMusicActive)
        val previous = Settings.preferences.all
        try {
            Settings.preferences.edit {
                putString("PreSoundUri", "android.resource://${app.packageName}/raw/bell_1")
                putInt("preparationTime", 0)
                putInt("LastSimpleTime", 60_000)
                putInt("tone_volume", 80)
            }
            ActivityScenario.launch(TimerActivity::class.java).use { scenario ->
                onView(withId(R.id.setButton)).perform(click())
                onView(withId(R.id.btnOk)).inRoot(isDialog()).perform(click())

                // Playback starts asynchronously in the sound service.
                val deadline = SystemClock.elapsedRealtime() + 3_000
                while (!audio.isMusicActive && SystemClock.elapsedRealtime() < deadline) {
                    SystemClock.sleep(50)
                }
                assertTrue("Expected the start bell during the countdown", audio.isMusicActive)
                scenario.onActivity {
                    assertEquals(60_000, it.mAlarmTaskManager!!.curTimerDurationVal)
                }
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                BodhiApp.instance!!.alarmTaskManager!!.stopAlarmsAndTicker()
            }
            val keys = listOf(
                "PreSoundUri", "preparationTime", "LastSimpleTime", "tone_volume",
                "timeString", "LastWasSimple"
            )
            Settings.preferences.edit {
                for (key in keys) {
                    when (val value = previous[key]) {
                        is String -> putString(key, value)
                        is Boolean -> putBoolean(key, value)
                        is Int -> putInt(key, value)
                        null -> remove(key)
                    }
                }
            }
        }
    }
}
