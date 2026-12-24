package per.goweii.wanandroid.core.theme

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import per.goweii.wanandroid.core.config.SettingUtils
import per.goweii.wanandroid.core.config.SettingUtils.ThemeMode

object ThemeModeManager {
    @JvmStatic
    fun isDarkMode(config: Configuration): Boolean =
        config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    @JvmStatic
    fun isDarkMode(context: Context): Boolean = isDarkMode(context.resources.configuration)

    @JvmStatic
    fun applyMode(context: Context) {
        val mode = SettingUtils.getInstance().themeMode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The system also uses this setting for the starting window.
            context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
                when (mode) {
                    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                    else -> UiModeManager.MODE_NIGHT_AUTO
                }
            )
        } else {
            AppCompatDelegate.setDefaultNightMode(
                when (mode) {
                    ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
            )
        }
    }
}
