package org.yuttadhammo.BodhiTimer.Util

import android.content.res.Resources
import android.media.AudioAttributes
import org.yuttadhammo.BodhiTimer.R
import org.yuttadhammo.BodhiTimer.BuildConfig
import kotlin.math.ln

object Sounds {
    const val DEFAULT_SOUND = "android.resource://${BuildConfig.APPLICATION_ID}/raw/bowl_low"

    // Persist resource names, not numeric IDs that can change between builds.
    fun choices(resources: Resources): Array<String> {
        val entries = resources.obtainTypedArray(R.array.sound_uris)
        try {
            return Array(entries.length()) { i ->
                val rawId = entries.getResourceId(i, 0)
                if (rawId == 0) entries.getString(i).orEmpty()
                else "android.resource://${BuildConfig.APPLICATION_ID}/raw/${resources.getResourceEntryName(rawId)}"
            }
        } finally {
            entries.recycle()
        }
    }

    val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun volumeGain(volume: Int): Float = when {
        volume <= 0 -> 0f
        volume >= 100 -> 1f
        else -> (1 - ln((100 - volume).toDouble()) / ln(100.0)).toFloat()
    }

    fun resolveUri(value: String): String {
        val uri = if (value == "sys_def") Settings.notificationUri else value
        return when (uri) {
            "system" -> Settings.systemUri
            "file" -> Settings.fileUri
            else -> uri
        }
    }
}
