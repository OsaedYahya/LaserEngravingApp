package osaed.laserengraving.app.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

object SettingsPrefs {
    private const val PREFS_NAME = "user_settings"
    private const val KEY_INSTANT_DITHERING = "instant_dithering"
    private const val KEY_THEME_MODE = "theme_mode"

    fun setInstantDithering(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_INSTANT_DITHERING, enabled) }
    }

    fun getInstantDithering(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_INSTANT_DITHERING, false)
    }

    enum class ThemeMode(val value: Int) {
        LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
        DARK(AppCompatDelegate.MODE_NIGHT_YES),
        SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);

        companion object {
            fun fromValue(value: Int): ThemeMode {
                return ThemeMode.entries.firstOrNull { it.value == value } ?: SYSTEM
            }
        }
    }

    // Save to preferences
    fun setThemeMode(context: Context, themeMode: ThemeMode) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit {
                putInt(KEY_THEME_MODE, themeMode.value)
            }
    }

    // Retrieve from preferences
    fun getThemeMode(context: Context): ThemeMode {
        val value = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getInt(KEY_THEME_MODE, ThemeMode.SYSTEM.value)
        return ThemeMode.fromValue(value)
    }
}