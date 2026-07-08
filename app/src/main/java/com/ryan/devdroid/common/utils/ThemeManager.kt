package com.ryan.devdroid.common.utils

import android.app.UiModeManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.getSystemService
import com.ryan.devdroid.domain.model.ThemeModel
import com.ryan.wanandroid.R
import com.ryan.wanandroid.module.main.ui.activity.MainActivity
import com.ryan.wanandroid.module.main.ui.activity.theme.MainActivityGold
import com.ryan.wanandroid.module.main.ui.activity.theme.MainActivityGreen
import com.ryan.wanandroid.module.main.ui.activity.theme.MainActivityPink
import com.ryan.wanandroid.module.main.ui.activity.theme.MainActivityRed
import com.ryan.wanandroid.utils.SettingUtils
import kotlinx.serialization.json.Json

private const val SP_NAME = "launcher_theme"
private const val SP_KEY_WILL_INSTALL = "willInstall"
private const val THEME_MODEL = "themeModel"

object ThemeManager {
    
    // 必须优先于 themeModel 声明，确保 themeModel 初始化读取 SP 时 spUtils 已可用
    private val spUtils by lazy {
        SPUtils.newInstance(SP_NAME)
    }
    
    /**
     * 冷启动时通过 runCatching 自动从 SP 中恢复 themeModel。
     * 若 SP 为空或解析失败，则回滚使用 ThemeModel.DEFAULT。
     */
    var themeModel: ThemeModel = runCatching {
        val json = spUtils.get(THEME_MODEL, "")
        if (json.isNotBlank()) Json.decodeFromString<ThemeModel>(json) else ThemeModel.DEFAULT
    }.getOrDefault(ThemeModel.DEFAULT)
        set(value) {
            field = value
            spUtils.save(THEME_MODEL, Json.encodeToString(value))
            GrayFilterHelper.refresh()
        }
    
    @JvmStatic
    fun isNightMode(config: Configuration) =
        (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    
    @JvmStatic
    fun isNightMode(context: Context) = isNightMode(context.resources.configuration)
    
    @JvmStatic
    fun applyThemeMode(context: Context) {
        val themeMode = SettingUtils.getInstance().themeMode
        
        // 1. Android 12+ 系统的 UiModeManager 适配
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val uiMode = when (themeMode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.NIGHT -> UiModeManager.MODE_NIGHT_YES
            }
            context.getSystemService<UiModeManager>()?.setApplicationNightMode(uiMode)
        }
        
        // 2. 传统的 AppCompatDelegate 适配
        val appCompatMode = when (themeMode) {
            ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            ThemeMode.NIGHT -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(appCompatMode)
    }
    
    fun isWillInstall(): Boolean = spUtils.get(SP_KEY_WILL_INSTALL, false)
    
    fun setWillInstall() = spUtils.save(SP_KEY_WILL_INSTALL, true)
    
    fun setNotInstall() = spUtils.save(SP_KEY_WILL_INSTALL, false)
    
    private fun getThemeStyle(themeName: String): ThemeStyle {
        if (themeName.isBlank()) return ThemeStyle.DEFAULT
        return ThemeStyle.entries.firstOrNull { it.displayName == themeName } ?: ThemeStyle.DEFAULT
    }
    
    fun getThemeStyleName(): String =
        if (themeModel.enableAtNow && themeModel.theme.isNotBlank()) themeModel.theme else ThemeStyle.DEFAULT.displayName
    
    fun getThemeStyleId(): Int = getThemeStyle(getThemeStyleName()).themeId
    
    fun isDefaultLauncher(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val componentName = ComponentName(context, ThemeStyle.DEFAULT.launcherActivityName)
        pm.getComponentEnabledSetting(componentName) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)
    
    fun resetLauncher(context: Context) = updateLauncher(context, ThemeStyle.DEFAULT.displayName)
    
    /**
     * 性能优化版：合并为单次循环遍历，且只有在组件状态与目标状态不一致时才发起 IPC 修改请求
     */
    fun updateLauncher(context: Context, themeName: String) {
        val targetStyle = getThemeStyle(themeName)
        val pm = context.packageManager
        
        ThemeStyle.entries.forEach { style ->
            runCatching {
                val componentName = ComponentName(context, style.launcherActivityName)
                val targetState = if (style == targetStyle) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                
                // 仅在状态不一致时更新，极大减少不必要的系统性能开销
                if (pm.getComponentEnabledSetting(componentName) != targetState) {
                    pm.setComponentEnabledSetting(
                        componentName,
                        targetState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
    
    
}

enum class ThemeMode(val modeId: Int) {
    SYSTEM(0), LIGHT(1), NIGHT(2);
    
    companion object {
        @JvmStatic
        fun fromModeId(id: Int): ThemeMode = entries.firstOrNull { it.modeId == id } ?: SYSTEM
    }
}

enum class ThemeStyle(val displayName: String, val themeId: Int, val launcherActivityName: String) {
    DEFAULT("default", 0, MainActivity::class.java.name), RED(
        "red",
        R.style.ThemeRed,
        MainActivityRed::class.java.name
    ),
    GREEN("green", R.style.ThemeGreen, MainActivityGreen::class.java.name), PINK(
        "pink",
        R.style.ThemePink,
        MainActivityPink::class.java.name
    ),
    GOLD("gold", R.style.ThemeGold, MainActivityGold::class.java.name)
}