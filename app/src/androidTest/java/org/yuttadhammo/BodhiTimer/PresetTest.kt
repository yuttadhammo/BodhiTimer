package org.yuttadhammo.BodhiTimer

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.longClick
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import org.junit.Test
import org.yuttadhammo.BodhiTimer.Util.Settings

class PresetTest {
    @Test
    fun clearingOnePresetSurvivesReopeningThePicker() {
        val previousTime = Settings.lastSimpleTime
        val previousFirst = Settings.preset1
        val previousFourth = Settings.preset4
        try {
            Settings.lastSimpleTime = 120_000
            ActivityScenario.launch(TimerActivity::class.java).use {
                onView(withId(R.id.setButton)).perform(click())
                onView(withId(R.id.btn1)).inRoot(isDialog()).perform(longClick())
                onView(withId(R.id.btn4)).inRoot(isDialog()).perform(longClick())
                onView(withId(R.id.btn1)).check(matches(withText("00:02:00")))

                onView(withId(R.id.text_min)).perform(click())
                onView(withId(R.id.btn1)).perform(longClick())
                onView(withId(R.id.btn1)).check(matches(withText(R.string.pre1)))
                onView(withId(R.id.btnCancel)).perform(click())

                onView(withId(R.id.setButton)).perform(click())
                onView(withId(R.id.btn1)).inRoot(isDialog()).check(matches(withText(R.string.pre1)))
                onView(withId(R.id.btn4)).check(matches(withText("00:02:00")))
                onView(withId(R.id.btnCancel)).perform(click())
            }
        } finally {
            Settings.lastSimpleTime = previousTime
            Settings.preset1 = previousFirst
            Settings.preset4 = previousFourth
        }
    }
}
