/*
    This file is part of Bodhi Timer.

    Bodhi Timer is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    Bodhi Timer is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with Bodhi Timer.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.yuttadhammo.BodhiTimer.Service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import org.yuttadhammo.BodhiTimer.BodhiApp
import org.yuttadhammo.BodhiTimer.Const.SessionTypes
import org.yuttadhammo.BodhiTimer.Models.AlarmTask
import org.yuttadhammo.BodhiTimer.Util.Notifications
import org.yuttadhammo.BodhiTimer.Util.Settings
import org.yuttadhammo.BodhiTimer.Util.Sounds
import timber.log.Timber

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = (context.applicationContext as BodhiApp).alarmTaskManager
        val timer = manager.onAlarmEnd(intent.getLongExtra(AlarmTask.EXTRA_DEADLINE, 0)) ?: return
        val uri = Sounds.resolveUri(timer.uri)
        val silent = uri.isEmpty() || Settings.toneVolume == 0
        val alwaysNotify = Settings.preferences.getBoolean("showAlwaysNotifications", false)
        if (alwaysNotify || (silent && timer.sessionType != SessionTypes.PREPARATION)) {
            Notifications.show(context, timer.duration)
        }
        if (silent) return

        val play = Intent(context, SoundService::class.java)
            .putExtra("uri", uri)
            .putExtra("duration", timer.duration)
        try {
            ContextCompat.startForegroundService(context, play)
        } catch (e: IllegalStateException) {
            Timber.w(e)
            Notifications.show(context, timer.duration)
        }
    }
}
