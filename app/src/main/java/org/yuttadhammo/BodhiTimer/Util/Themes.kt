/*
 * Themes.kt
 * Copyright (C) 2014-2022 BodhiTimer developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.yuttadhammo.BodhiTimer.Util

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import com.google.android.material.color.MaterialColors
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.yuttadhammo.BodhiTimer.R

object Themes {
    fun applyInsets(activity: Activity) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val content = activity.findViewById<View>(android.R.id.content)
        val surface = MaterialColors.getColor(content, com.google.android.material.R.attr.colorSurface)
        content.setBackgroundColor(surface)
        val light = ColorUtils.calculateLuminance(surface) > 0.5
        WindowCompat.getInsetsController(activity.window, content).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
        ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(content)
    }

    fun applyTheme(context: Context?) {
        if (context == null) return
        val style = getStyleFromSettings(context)
        // First set the theme (light, dark, etc.)
        context.setTheme(style)
        // Then set an overlay controlling the status bar behaviour etc.
        context.setTheme(R.style.BodhiTheme_Base)
    }

    private fun getStyleFromSettings(context: Context): Int {
        return when (Settings.theme.lowercase()) {
            context.getString(R.string.setting_key_theme_dark) -> {
                R.style.BodhiTheme_Dark
            }
            context.getString(R.string.setting_key_theme_light) -> {
                R.style.BodhiTheme_Light
            }
            context.getString(R.string.setting_key_theme_black) -> {
                R.style.BodhiTheme_Black
            }
            else -> {
                R.style.BodhiTheme_DayNight
            }
        }
    }

}