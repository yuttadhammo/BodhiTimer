package org.yuttadhammo.BodhiTimer.Service

import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.IBinder
import android.os.PowerManager
import org.yuttadhammo.BodhiTimer.Util.Notifications
import org.yuttadhammo.BodhiTimer.Util.Settings
import org.yuttadhammo.BodhiTimer.Util.Sounds
import timber.log.Timber
import java.io.IOException

/** Runs only while a bell is preparing or playing. Short intervals may overlap. */
class SoundService : Service() {
    private val players = mutableSetOf<MediaPlayer>()
    private var latestStartId = 0

    override fun onStartCommand(intent: Intent, flags: Int, startId: Int): Int {
        startForeground(1312, Notifications.getServiceNotification(this))
        latestStartId = startId
        val duration = intent.getIntExtra("duration", 0)
        val player = MediaPlayer()
        players.add(player)
        fun failed() {
            finish(player)
            Notifications.show(this, duration)
        }

        try {
            player.setAudioAttributes(Sounds.attributes)
            player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            player.setOnCompletionListener(::finish)
            player.setOnErrorListener { _, what, extra ->
                Timber.w("Bell playback failed: %d, %d", what, extra)
                failed()
                true
            }
            player.setOnPreparedListener { it.start() }
            val gain = Sounds.volumeGain(Settings.toneVolume)
            player.setVolume(gain, gain)
            player.setDataSource(this, Uri.parse(intent.getStringExtra("uri")!!))
            player.prepareAsync()
        } catch (e: IOException) {
            Timber.w(e)
            failed()
        } catch (e: RuntimeException) {
            // A document provider may have revoked access to a custom sound.
            Timber.w(e)
            failed()
        }
        return START_NOT_STICKY
    }

    private fun finish(player: MediaPlayer) {
        if (players.remove(player)) player.release()
        if (players.isEmpty()) stopSelfResult(latestStartId)
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onDestroy() {
        players.forEach { it.release() }
        players.clear()
        super.onDestroy()
    }
}
