package org.yuttadhammo.BodhiTimer.Models

import android.app.Application
import android.app.NotificationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.edit
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import org.yuttadhammo.BodhiTimer.Const.TimerState.PAUSED
import org.yuttadhammo.BodhiTimer.Const.TimerState.RUNNING
import org.yuttadhammo.BodhiTimer.Const.TimerState.STOPPED
import org.yuttadhammo.BodhiTimer.R
import org.yuttadhammo.BodhiTimer.Util.Notifications
import org.yuttadhammo.BodhiTimer.Util.Settings
import org.yuttadhammo.BodhiTimer.Util.Time
import timber.log.Timber

/** Owned by BodhiApp. The activity and the explicit alarm receiver both run on the main thread. */
class AlarmTaskManager(private val app: Application) {
    private val alarm = AlarmTask(app)
    private val prefs = Settings.preferences
    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { updateClock() }
    private var visible = false

    private var list = TimerList(Settings.timeString)
    private var index = prefs.getInt("Interval", 0)
    private var deadline = prefs.getLong("TimeStamp", 0)
    private var remaining = prefs.getInt("CurrentTimeLeft", 0)
    private val current get() = list.timers[index]

    private val state = MutableLiveData(prefs.getInt("State", STOPPED))
    val currentState: LiveData<Int> get() = state
    private val timeLeft = MutableLiveData(0)
    val curTimerLeft: LiveData<Int> get() = timeLeft
    private val duration = MutableLiveData(0)
    val curTimerDuration: LiveData<Int> get() = duration
    private val timerText = MutableLiveData<String>()
    private val previewText = MutableLiveData<String>()
    fun getTimerText(): LiveData<String> = timerText
    fun getPreviewText(): LiveData<String> = previewText

    init {
        if (list.timers.isEmpty()) {
            list.timers.add(TimerList.Timer(Settings.lastSimpleTime.coerceAtLeast(1000), "sys_def"))
        }
        // Older versions saved the elapsed session time indirectly, without an interval index.
        if (state.value == PAUSED && !prefs.contains("Interval")) {
            val total = prefs.getInt("SessionDuration", 0)
            var elapsed = total - prefs.getInt("SessionTimeLeft", total)
            while (index < list.timers.lastIndex && elapsed >= current.duration) {
                elapsed -= current.duration
                index++
            }
        }
        if (index !in list.timers.indices) stop() else refresh()
    }

    fun setVisible(value: Boolean) {
        visible = value
        // A force-stop or reboot clears AlarmManager entries but leaves preferences intact.
        if (visible && state.value == RUNNING && !alarm.isScheduled()) {
            stop()
        } else {
            updateClock()
        }
    }

    fun select(timers: TimerList) {
        if (timers.timers.isEmpty()) return
        stop()
        list = timers
        Settings.timeString = timers.string
        refresh()
    }

    fun refreshNotification() {
        if (state.value == RUNNING) Notifications.showCountdown(app, deadline)
    }

    fun canSchedule() = alarm.canSchedule()

    fun start() {
        if (state.value == RUNNING) return
        val delay = if (state.value == PAUSED) remaining else current.duration
        startInterval(System.currentTimeMillis() + delay)
    }

    private fun startInterval(end: Long) {
        try {
            if (!alarm.canSchedule()) throw SecurityException("Exact alarms disabled")
            alarm.schedule(end)
        } catch (e: SecurityException) {
            Timber.w(e)
            stop()
            Toast.makeText(app, R.string.alarm_permission_required, Toast.LENGTH_LONG).show()
            return
        }
        deadline = end
        if (state.value != RUNNING) startDnd()
        save(RUNNING)
        Notifications.showCountdown(app, end)
    }

    fun timerPause() {
        if (state.value != RUNNING) return
        remaining = (deadline - System.currentTimeMillis()).coerceIn(1L, current.duration.toLong()).toInt()
        clearAlarm()
        save(PAUSED)
    }

    fun stop() {
        clearAlarm()
        index = 0
        save(STOPPED)
    }

    private fun clearAlarm() {
        alarm.cancel()
        deadline = 0
        stopDnd()
        Notifications.clearCountdown(app)
    }

    /** Reject late deliveries from a cancelled or superseded timer. */
    fun onAlarmEnd(expectedDeadline: Long): TimerList.Timer? {
        if (state.value != RUNNING || deadline != expectedDeadline) return null
        val completed = current
        when {
            index < list.timers.lastIndex -> index++
            Settings.autoRestart -> index = 0
            else -> {
                stop()
                return completed
            }
        }
        startInterval(System.currentTimeMillis() + current.duration)
        return completed
    }

    private fun save(newState: Int) {
        prefs.edit {
            putInt("State", newState)
            putInt("Interval", index)
            putLong("TimeStamp", deadline)
            putInt("CurrentTimeLeft", remaining)
        }
        state.value = newState
        refresh()
    }

    private fun refresh() {
        duration.value = current.duration
        val next = list.timers.drop(index + 1)
        previewText.value = next.joinToString("\n", limit = 2, truncated = "...") {
            Time.time2hms(it.duration)
        }
        updateClock()
    }

    // The ticker only draws the UI. AlarmManager delivers the bell even after process death.
    private fun updateClock() {
        handler.removeCallbacks(tick)
        val left = when (state.value) {
            RUNNING -> (deadline - System.currentTimeMillis()).coerceIn(0L, current.duration.toLong()).toInt()
            PAUSED -> remaining
            else -> current.duration
        }
        timeLeft.value = left
        val text = Time.time2hms(((left + 999L) / 1000 * 1000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        if (timerText.value != text) timerText.value = text
        if (visible && state.value == RUNNING && left > 0) handler.postDelayed(tick, 100)
    }

    private val notifications get() = app.getSystemService(NotificationManager::class.java)

    private fun startDnd() {
        if (!Settings.doNotDisturb || !notifications.isNotificationPolicyAccessGranted) return
        // From Android 15 the app owns a separate automatic rule. Turn that rule off at the end.
        val restore = if (Build.VERSION.SDK_INT >= 35) NotificationManager.INTERRUPTION_FILTER_ALL
            else notifications.currentInterruptionFilter
        try {
            notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            prefs.edit { putInt("PreviousFilter", restore) }
        } catch (e: SecurityException) {
            Timber.w(e)
        }
    }

    private fun stopDnd() {
        val restore = prefs.getInt("PreviousFilter", 0)
        if (restore == 0) return
        try {
            notifications.setInterruptionFilter(restore)
        } catch (e: SecurityException) {
            Timber.w(e)
        }
        prefs.edit { remove("PreviousFilter") }
    }
}
