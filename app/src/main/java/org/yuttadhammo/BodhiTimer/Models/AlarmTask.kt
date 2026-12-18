package org.yuttadhammo.BodhiTimer.Models

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.yuttadhammo.BodhiTimer.Service.TimerReceiver
import org.yuttadhammo.BodhiTimer.Util.Notifications

/** One outstanding alarm for the current interval, independent of the app process. */
class AlarmTask(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)
    private val intent get() = Intent(context, TimerReceiver::class.java)

    fun canSchedule() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        manager.canScheduleExactAlarms()

    fun schedule(deadline: Long) {
        val openTimer = Notifications.openTimer(context)
        val alarm = PendingIntent.getBroadcast(
            context, 0, intent.putExtra(EXTRA_DEADLINE, deadline),
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(deadline, openTimer), alarm)
    }

    private fun existing(): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )

    fun isScheduled() = existing() != null

    fun cancel() {
        existing()?.let {
            manager.cancel(it)
            it.cancel()
        }
    }

    companion object {
        const val EXTRA_DEADLINE = "deadline"
    }
}
