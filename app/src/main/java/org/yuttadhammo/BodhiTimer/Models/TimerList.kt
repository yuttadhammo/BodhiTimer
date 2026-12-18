package org.yuttadhammo.BodhiTimer.Models

import org.yuttadhammo.BodhiTimer.Const.SessionTypes

class TimerList(serialized: String = "") {
    data class Timer(
        val duration: Int,
        val uri: String,
        val sessionType: SessionTypes = SessionTypes.REAL
    )

    // Keep the original format, including the optional third field in older presets.
    val timers = serialized.split('^').mapNotNullTo(ArrayList()) { item ->
        val fields = item.split('#', limit = 3)
        val duration = fields[0].toIntOrNull() ?: return@mapNotNullTo null
        if (duration <= 0 || fields.size < 2) return@mapNotNullTo null
        val type = if (fields.getOrNull(2) == SessionTypes.PREPARATION.name)
            SessionTypes.PREPARATION else SessionTypes.REAL
        Timer(duration, fields[1], type)
    }

    val string: String
        get() = timers.joinToString("^") { "${it.duration}#${it.uri}#${it.sessionType}" }

    companion object {
        fun fromSeconds(times: String): TimerList {
            val list = TimerList()
            for (value in times.split(',')) {
                val seconds = value.toIntOrNull() ?: continue
                if (seconds in 1..Int.MAX_VALUE / 1000) {
                    list.timers.add(Timer(seconds * 1000, "sys_def"))
                }
            }
            return list
        }
    }
}
