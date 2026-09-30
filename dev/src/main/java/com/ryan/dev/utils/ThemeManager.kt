package com.ryan.dev.utils

import android.app.UiModeManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.getSystemService
import com.ryan.dev.common.utils.ActivityStackManager
import com.ryan.dev.common.utils.AppManager
import com.ryan.dev.utils.ThemeManager.applyThemeMode
import com.ryan.dev.utils.ThemeManager.getThemeStyleId
import com.ryan.dev.utils.ThemeManager.isNightMode
import com.ryan.dev.utils.ThemeManager.requestLauncherIconUpdate
import com.ryan.dev.utils.ThemeManager.themeMode
import com.ryan.dev.utils.ThemeManager.themeSkin
import com.ryan.dev.utils.ThemeManager.updateLauncher
import com.ryan.wanandroid.R

private const val SP_NAME = "ThemeConfig"
private const val SP_KEY_THEME_MODE = "themeMode"
private const val SP_KEY_THEME_SKIN = "themeSkin"
private const val SP_KEY_INSTALL_PENDING = "installPending"

private const val TAG = "ThemeManager"

/**
 * 主题管理类 — 日/夜模式 + 皮肤 + 桌面图标的统一入口。
 *
 * ### 职责边界（三件互相独立又互相关联的事）
 * 1. **日/夜模式**（[ThemeMode]）— 明暗切换，见 [applyThemeMode] / [isNightMode]
 * 2. **皮肤切换**（[ThemeSkin]）— 品牌配色 + style 资源，见 [getThemeStyleId]
 * 3. **桌面图标切换**（activity-alias 启停）— 见 [updateLauncher] / [requestLauncherIconUpdate]
 *
 * ### 用法
 * ```kotlin
 * // 初始化（只需一次）
 * ThemeManager.init(application)
 *
 * // 切换日/夜（一行搞定：持久化 + 应用到系统 + 自动 recreate）
 * ThemeManager.themeMode = ThemeMode.NIGHT
 *
 * // 切换皮肤（一行搞定：持久化 + 图标标记 + recreate）
 * ThemeManager.themeSkin = ThemeSkin.RED
 * ```
 */
object ThemeManager {

    // ─────────────────────────────────────────────────────────────────────────
    // 持久化存储
    // ─────────────────────────────────────────────────────────────────────────

    private val prefs by lazy { Prefs.named(SP_NAME) }

    /**
     * 当前日/夜模式。
     * 赋值时自动持久化并应用到系统（触发 Activity recreate）。
     * 冷启动从 SP 恢复时走属性初始化器，不触发副作用。
     */
    var themeMode: ThemeMode = runCatching {
        ThemeMode.fromCode(prefs.getInt(SP_KEY_THEME_MODE, ThemeMode.SYSTEM.code))
    }.getOrDefault(ThemeMode.SYSTEM)
        set(value) {
            if (field == value) return
            field = value
            prefs.put(SP_KEY_THEME_MODE, value.code)
            applyThemeMode(AppManager.app)
        }

    /**
     * 当前皮肤。
     * 赋值时自动持久化、标记图标待更新、recreate 所有 Activity。
     * 冷启动从 SP 恢复时走属性初始化器，不触发副作用。
     */
    var themeSkin: ThemeSkin = runCatching {
        ThemeSkin.fromCode(prefs.getInt(SP_KEY_THEME_SKIN, ThemeSkin.DEFAULT.code))
    }.getOrDefault(ThemeSkin.DEFAULT)
        set(value) {
            if (field == value) return
            field = value
            prefs.put(SP_KEY_THEME_SKIN, value.code)
            requestLauncherIconUpdate()
            ActivityStackManager.recreateAll()
        }

    // ─────────────────────────────────────────────────────────────────────────
    // 初始化
    // ─────────────────────────────────────────────────────────────────────────

    private var initialized = false

    /**
     * 主题系统初始化 — Application / Initializer 中调用一次。
     * 重复调用安全，只生效一次。
     */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        applyThemeMode(context)
        ActivityStackManager.addListener(onCreated = { activity, _ ->
            val themeId = getThemeStyleId()
            if (themeId > 0) {
                activity.setTheme(themeId)
            }
        })
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 日 / 夜模式
    // ─────────────────────────────────────────────────────────────────────────

    fun isNightMode(config: Configuration): Boolean =
        (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun isNightMode(context: Context): Boolean = isNightMode(context.resources.configuration)

    /**
     * 将 [themeMode] 应用到系统。
     * API 31+ 走 [UiModeManager]，全版本兜底 [AppCompatDelegate]。
     */
    fun applyThemeMode(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val uiMode = when (themeMode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.DAY -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.NIGHT -> UiModeManager.MODE_NIGHT_YES
            }
            context.getSystemService<UiModeManager>()?.setApplicationNightMode(uiMode)
        }
        val appCompatMode = when (themeMode) {
            ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            ThemeMode.DAY -> AppCompatDelegate.MODE_NIGHT_NO
            ThemeMode.NIGHT -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(appCompatMode)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 皮肤（主题样式）
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 当前皮肤对应的 style 资源 id。
     * [ThemeSkin.DEFAULT] 返回 0，调用方需判断 `id > 0` 才调用 `Activity.setTheme()`。
     */
    fun getThemeStyleId(): Int = themeSkin.themeId

    // ─────────────────────────────────────────────────────────────────────────
    // 安装挂起状态（守护"是否可以安全切换桌面图标"）
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 是否存在"待安装的换肤 APK"。
     * 安装流程进行中时，应暂停图标切换操作。
     */
    fun isInstallPending(): Boolean = prefs.getBoolean(SP_KEY_INSTALL_PENDING, false)

    /** 标记"存在待安装的换肤 APK"。安装流程触发前调用。 */
    fun markInstallPending() = prefs.put(SP_KEY_INSTALL_PENDING, true)

    /** 清除"待安装"标记。安装失败 / 冷启动自愈时调用。 */
    fun clearInstallPending() = prefs.put(SP_KEY_INSTALL_PENDING, false)

    // ─────────────────────────────────────────────────────────────────────────
    // 桌面图标切换（activity-alias 组件启停）
    // ─────────────────────────────────────────────────────────────────────────

    /** 当前系统启用的桌面图标是否为默认样式。 */
    fun isDefaultLauncher(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val cn = ComponentName(context.packageName, ThemeSkin.DEFAULT.launcherActivityName)
        pm.getComponentEnabledSetting(cn) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

    /** 将桌面图标重置为默认样式。 */
    fun resetLauncher(context: Context) = updateLauncher(context, ThemeSkin.DEFAULT)

    /**
     * 将桌面图标切换为指定皮肤对应的 activity-alias。
     *
     * 两轮操作保证"至少有一个 alias 处于启用状态"：
     * 1. 先启用目标
     * 2. 再禁用其余
     */
    fun updateLauncher(context: Context, skin: ThemeSkin) {
        val pm = context.packageManager
        setComponentEnabled(pm, context.packageName, skin, enabled = true)
        ThemeSkin.entries.forEach { s ->
            if (s != skin) setComponentEnabled(pm, context.packageName, s, enabled = false)
        }
    }

    /** 单个 activity-alias 组件的启停。先查状态避免不必要的 IPC。 */
    private fun setComponentEnabled(
        pm: PackageManager,
        packageName: String,
        skin: ThemeSkin,
        enabled: Boolean
    ) {
        runCatching {
            val cn = ComponentName(packageName, skin.launcherActivityName)
            val targetState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (pm.getComponentEnabledSetting(cn) != targetState) {
                pm.setComponentEnabledSetting(cn, targetState, PackageManager.DONT_KILL_APP)
            }
        }.onFailure {
            Log.e(TAG, "setComponentEnabled failed: skin=${skin.name}, enabled=$enabled", it)
        }
    }

    /**
     * 查询当前系统里真正处于 enabled 状态的入口组件类名。
     * 直接查询 PM 真实状态，不依赖 [themeSkin] 的逻辑值（可能存在切换窗口期）。
     */
    fun getCurrentEnabledLauncherComponentName(context: Context): String {
        val pm = context.packageManager
        return ThemeSkin.entries.firstOrNull { skin ->
            runCatching {
                pm.getComponentEnabledSetting(
                    ComponentName(context.packageName, skin.launcherActivityName)
                ) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }.getOrDefault(false)
        }?.launcherActivityName ?: ThemeSkin.DEFAULT.launcherActivityName
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 桌面图标"无感切换"调度（切后台时才真正切换）
    // ─────────────────────────────────────────────────────────────────────────

    @Volatile
    private var iconUpdatePending = false

    /** 常驻前后台监听器，首次 [requestLauncherIconUpdate] 时惰性注册。 */
    private val foregroundListener: Unit by lazy {
        AppManager.addForegroundListener(object : AppManager.ForegroundListener {
            override fun onBackground() {
                if (!iconUpdatePending) return
                if (isInstallPending()) return  // 安装中，保留 pending 等下次
                iconUpdatePending = false
                updateLauncher(AppManager.app, themeSkin)
            }
        })
    }

    /**
     * 请求在下一次进入后台时同步桌面图标。
     * 调用方只需在皮肤变化时调用，不需要关心监听器注册时机。
     */
    fun requestLauncherIconUpdate() {
        foregroundListener // 触发惰性注册（类型 Unit，无警告）
        iconUpdatePending = true
    }

    /**
     * 覆盖安装后校正桌面图标（由 PackageReplacedReceiver 调用）。
     * 兼容应用内安装 / 用户手动安装两条路径。
     */
    fun syncLauncherAfterInstall(context: Context) {
        if (isInstallPending()) clearInstallPending()
        updateLauncher(context, themeSkin)
    }
}

/**
 * 日 / 夜模式（只关心明暗，与皮肤无关）。
 */
enum class ThemeMode(val code: Int) {
    SYSTEM(0), DAY(1), NIGHT(2);

    companion object {
        fun fromCode(code: Int): ThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

/**
 * 皮肤（品牌配色 + style 资源 + 桌面图标组件），与日/夜模式无关。
 *
 * @param code SP 持久化用的整数标识
 * @param themeId 对应的 style 资源 id，0 表示使用默认主题
 * @param launcherActivityName 对应的 activity-alias 组件全限定类名，用于桌面图标切换
 */
enum class ThemeSkin(
    val code: Int,
    val themeId: Int,
    val launcherActivityName: String
) {
    DEFAULT(0, 0, "com.ryan.wanandroid.feature.main.ui.activity.MainActivity"),
    RED(1, R.style.AppTheme_Red, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityRed"),
    GREEN(2, R.style.AppTheme_Green, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityGreen"),
    GOLD(3, R.style.AppTheme_Gold, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityGold"),
    PINK(4, R.style.AppTheme_Pink, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityPink");

    companion object {
        fun fromCode(code: Int): ThemeSkin =
            entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}
