package org.yuttadhammo.BodhiTimer.Util

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import org.yuttadhammo.BodhiTimer.R
import org.yuttadhammo.BodhiTimer.TimerActivity
import timber.log.Timber


object Notifications {

    private const val ALARM_CHANNEL_ID = "ALARMS"
    private const val SERVICE_CHANNEL_ID = "SERVICE"
    private const val COUNTDOWN_ID = 1311

    fun showCountdown(context: Context, deadline: Long) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
        val countdown = serviceBuilder(context)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(deadline)
            .setShowWhen(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            countdown.setUsesChronometer(true).setChronometerCountDown(true)
        }
        context.getSystemService(NotificationManager::class.java).notify(COUNTDOWN_ID, countdown.build())
    }

    fun clearCountdown(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(COUNTDOWN_ID)
    }

    fun show(context: Context, time: Int) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
        Timber.v("Showing notification... $time")

        val mNotificationManager = context.getSystemService(NotificationManager::class.java)

        // Construct strings
        val setTimeStr = Time.time2humanStr(context, time)
        val text = context.getText(R.string.Notification)
        val textLatest: CharSequence =
            String.format(context.getString(R.string.timer_for_x), setTimeStr)


        // Create the notification
        val mBuilder = NotificationCompat.Builder(context.applicationContext, ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.notification)
            .setContentTitle(text)
            .setContentText(textLatest)
            .setContentIntent(openTimer(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        // Handle light and vibrate in older devices
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            legacyHandler(mBuilder, PreferenceManager.getDefaultSharedPreferences(context))
        }

        mNotificationManager.notify(0, mBuilder.build())
    }

    fun getServiceNotification(context: Context) = serviceBuilder(context)
        .setContentText(context.getText(R.string.playing_bell))
        .build()

    fun openTimer(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, TimerActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )

    private fun serviceBuilder(context: Context): NotificationCompat.Builder {

        return NotificationCompat.Builder(context, SERVICE_CHANNEL_ID)
            .setContentTitle(context.getText(R.string.app_name))
            .setContentText(context.getText(R.string.service_text))
            .setSmallIcon(R.drawable.notification)
            .setContentIntent(openTimer(context))
            .setSilent(true)
    }

    private fun legacyHandler(mBuilder: NotificationCompat.Builder, prefs: SharedPreferences) {
        val vibrate = prefs.getBoolean("Vibrate", true)
        val led = prefs.getBoolean("LED", false)

        // Vibrate
        if (vibrate) {
            mBuilder.setDefaults(Notification.DEFAULT_VIBRATE)
        }

        // Have a light
        if (led) {
            mBuilder.setLights(-0xff0100, 300, 1000)
        }
    }

    fun createNotificationChannel(context: Context) {
        // Get Notification Manager & Prefs
        val mNotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)

        // Create the NotificationChannel, but only on API 26+ because
        // the NotificationChannel class is new and not in the support library
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            var name: CharSequence = context.getString(R.string.alarm_channel_name)
            var description = context.getString(R.string.alarm_channel_description)
            var importance = NotificationManager.IMPORTANCE_HIGH

            val alarmChannel = NotificationChannel(ALARM_CHANNEL_ID, name, importance)
            alarmChannel.description = description

            // Customize
            val vibrate = prefs.getBoolean("Vibrate", true)
            val led = prefs.getBoolean("LED", false)

            // Vibrate
            if (vibrate) {
                val pattern = longArrayOf(0, 400, 200, 400)
                alarmChannel.vibrationPattern = pattern
                alarmChannel.enableVibration(true)
            }

            // Have a light
            if (led) {
                alarmChannel.lightColor = -0xff0100
                alarmChannel.enableLights(true)
            }

            // We are playing the sound ourselves,
            // because notification channels don't allow changing sounds.
            alarmChannel.setSound(null, null)

            // Register the channel with the system; you can't change the importance
            // or other notification behaviors after this
            mNotificationManager.createNotificationChannel(alarmChannel)

            name = context.getString(R.string.service_channel_name)
            description = context.getString(R.string.service_channel_description)
            importance = NotificationManager.IMPORTANCE_LOW

            val serviceChannel = NotificationChannel(SERVICE_CHANNEL_ID, name, importance)
            serviceChannel.description = description
            mNotificationManager.createNotificationChannel(serviceChannel)
        }
    }
}
