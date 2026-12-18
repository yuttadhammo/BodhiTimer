package org.yuttadhammo.BodhiTimer

import android.Manifest
import android.app.AlarmManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.longClick
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.yuttadhammo.BodhiTimer.Const.TimerState.PAUSED
import org.yuttadhammo.BodhiTimer.Const.TimerState.RUNNING
import org.yuttadhammo.BodhiTimer.Const.TimerState.STOPPED
import org.yuttadhammo.BodhiTimer.Models.AlarmTask
import org.yuttadhammo.BodhiTimer.Models.AlarmTaskManager
import org.yuttadhammo.BodhiTimer.Models.TimerList
import org.yuttadhammo.BodhiTimer.Util.Settings
import org.yuttadhammo.BodhiTimer.Util.Sounds
import org.yuttadhammo.BodhiTimer.Util.Time

@RunWith(AndroidJUnit4::class)
class TimerActivityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as BodhiApp
    private val manager = app.alarmTaskManager
    private val alarm = AlarmTask(app)

    @Before
    fun prepare() {
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(
                app.packageName, Manifest.permission.POST_NOTIFICATIONS
            )
        }
        instrumentation.runOnMainSync {
            Settings.advTimeString = ""
            Settings.lastSimpleTime = 120000
            Settings.autoRestart = false
            manager.select(TimerList.fromSeconds("120"))
        }
    }

    @After
    fun cancel() {
        instrumentation.runOnMainSync {
            manager.stop()
            Settings.autoRestart = false
        }
    }

    @Test
    fun pickerSchedulesPausesResumesAndClears() {
        ActivityScenario.launch(TimerActivity::class.java).use { scenario ->
            onView(withId(R.id.text_top)).check(matches(withText("2:00")))
            onView(withId(R.id.setButton)).perform(click())
            onView(withId(R.id.btnOk)).inRoot(isDialog()).perform(click())
            onView(withId(R.id.stopButton)).check(matches(isDisplayed()))
            assertTrue(alarm.isScheduled())
            assertEquals(app.packageName, app.getSystemService(AlarmManager::class.java)
                .nextAlarmClock.showIntent.creatorPackage)
            onView(withId(R.id.pauseButton)).perform(click())
            assertEquals(PAUSED, manager.currentState.value)
            assertFalse(alarm.isScheduled())
            val remaining = manager.curTimerLeft.value
            scenario.recreate()
            assertEquals(remaining, manager.curTimerLeft.value)
            onView(withId(R.id.pauseButton)).perform(click())
            assertEquals(RUNNING, manager.currentState.value)
            assertTrue(alarm.isScheduled())
            onView(withId(R.id.stopButton)).perform(click())
            assertEquals(STOPPED, manager.currentState.value)
            assertFalse(alarm.isScheduled())
            onView(withId(R.id.text_top)).check(matches(withText("2:00")))
        }
    }

    @Test
    fun advancedIntervalsCanBeSavedReopenedAndStarted() {
        ActivityScenario.launch(TimerActivity::class.java).use {
            onView(withId(R.id.setButton)).perform(click())
            onView(withId(R.id.btnadv)).inRoot(isDialog()).perform(click())
            onView(withId(R.id.mins)).perform(replaceText("2"), closeSoftKeyboard())
            onView(withId(R.id.secs)).perform(replaceText("01"), closeSoftKeyboard())
            onView(withId(R.id.add)).perform(click())
            val label = Time.time2humanStr(app, 121000)
            onView(withId(R.id.time)).check(matches(withText(label)))
            onView(withId(R.id.sound)).check(matches(withText(R.string.sys_def)))
            onView(withId(R.id.save)).perform(click())
            onView(withId(R.id.btnadv)).inRoot(isDialog()).perform(longClick())
            onView(withId(R.id.time)).check(matches(withText(label)))
            onView(withId(R.id.save)).perform(click())
            onView(withId(R.id.btnadv)).inRoot(isDialog()).perform(click())
            onView(withId(R.id.stopButton)).check(matches(isDisplayed()))
            assertEquals(121000, manager.curTimerDuration.value)
            assertEquals(RUNNING, manager.currentState.value)
            assertTrue(alarm.isScheduled())
        }
    }

    @Test
    fun onlyCurrentAlarmAdvancesAndAutoRestartReturnsToFirstInterval() {
        instrumentation.runOnMainSync {
            manager.select(TimerList.fromSeconds("60,90"))
            manager.start()
            val first = Settings.preferences.getLong("TimeStamp", 0)
            assertTrue(first > System.currentTimeMillis())
            assertEquals(60000, manager.onAlarmEnd(first)?.duration)
            assertNull(manager.onAlarmEnd(first))
            assertEquals(90000, manager.curTimerDuration.value)
            Settings.autoRestart = true
            val second = Settings.preferences.getLong("TimeStamp", 0)
            assertEquals(90000, manager.onAlarmEnd(second)?.duration)
            assertEquals(60000, manager.curTimerDuration.value)
            assertTrue(alarm.isScheduled())
            val cancelled = Settings.preferences.getLong("TimeStamp", 0)
            manager.stop()
            assertNull(manager.onAlarmEnd(cancelled))
            assertFalse(alarm.isScheduled())
        }
    }

    @Test
    fun pausedSessionFromBeforeTheUpgradeResumesInTheCorrectInterval() {
        instrumentation.runOnMainSync {
            Settings.timeString = "5000##PREPARATION^60000#sys_def#REAL^90000#sys_def#REAL"
            Settings.preferences.edit()
                .remove("Interval")
                .putInt("State", PAUSED)
                .putInt("SessionDuration", 155000)
                .putInt("SessionTimeLeft", 130000)
                .putInt("CurrentTimeLeft", 40000)
                .apply()
            val restored = AlarmTaskManager(app)
            assertEquals(PAUSED, restored.currentState.value)
            assertEquals(60000, restored.curTimerDuration.value)
            assertEquals(40000, restored.curTimerLeft.value)
            restored.start()
            val deadline = Settings.preferences.getLong("TimeStamp", 0)
            assertEquals(60000, restored.onAlarmEnd(deadline)?.duration)
            assertEquals(90000, restored.curTimerDuration.value)
            restored.stop()
        }
    }

    @Test
    fun legacyDefaultBellStillResolvesAfterResourceIdsChange() {
        val prefix = "android.resource://${app.packageName}/"
        assertEquals(Sounds.DEFAULT_SOUND, Sounds.resolveUri("${prefix}2131820553"))
        assertEquals(Sounds.DEFAULT_SOUND, Sounds.resolveUri("${prefix}raw/bowl1"))
        for (uri in listOf("${prefix}raw/bell", "android.resource://other/123", "content://media/123", "")) {
            assertEquals(uri, Sounds.resolveUri(uri))
        }
    }

    @Test
    fun everyBuiltInSoundCanBeDecodedFromThisPackage() {
        val sounds = Sounds.choices(app.resources)
        assertEquals(app.resources.getStringArray(R.array.sound_names).size, sounds.size)
        assertEquals("", sounds.first())
        assertTrue(Sounds.DEFAULT_SOUND in sounds)
        val local = sounds.filter { it.startsWith("android.resource://") }
        assertEquals(14, local.size)
        for (uri in local) {
            assertEquals(app.packageName, Uri.parse(uri).authority)
            val player = MediaPlayer()
            try {
                player.setDataSource(app, Uri.parse(uri))
                player.prepare()
                assertTrue(uri, player.duration > 0)
            } finally {
                player.release()
            }
        }
    }
}
