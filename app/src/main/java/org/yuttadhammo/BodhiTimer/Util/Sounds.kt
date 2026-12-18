package org.yuttadhammo.BodhiTimer.Util

import android.content.res.Resources
import android.media.AudioAttributes
import org.yuttadhammo.BodhiTimer.BuildConfig
import org.yuttadhammo.BodhiTimer.R
import kotlin.math.ln

object Sounds {
    private const val RESOURCE_PREFIX = "android.resource://${BuildConfig.APPLICATION_ID}/"
    const val DEFAULT_SOUND = "${RESOURCE_PREFIX}raw/bowl_low"

    // Persist resource names, not numeric IDs that can change between builds.
    fun choices(resources: Resources): Array<String> {
        val entries = resources.obtainTypedArray(R.array.sound_uris)
        try {
            return Array(entries.length()) { i ->
                val rawId = entries.getResourceId(i, 0)
                if (rawId == 0) entries.getString(i).orEmpty()
                else "${RESOURCE_PREFIX}raw/${resources.getResourceEntryName(rawId)}"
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

    // 6.3.0 saved the numeric ID of bowl1 for the default bell. Only the default
    // used an ID. Explicitly selected sounds were already stored by name.
    fun normalize(value: String): String {
        if (!value.startsWith(RESOURCE_PREFIX)) return value
        val path = value.removePrefix(RESOURCE_PREFIX)
        return if (path.toIntOrNull() != null || path == "raw/bowl1") DEFAULT_SOUND else value
    }

    fun resolveUri(value: String): String {
        val uri = if (value == "sys_def") Settings.notificationUri else value
        val sound = when (uri) {
            "system" -> Settings.systemUri
            "file" -> Settings.fileUri
            else -> uri
        }
        return normalize(sound)
    }
}
