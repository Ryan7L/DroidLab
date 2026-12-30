package per.goweii.wanandroid.core.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.storage.SharedPrefsStore
import per.goweii.wanandroid.feature.main.activity.MainActivity
import per.goweii.wanandroid.feature.main.activity.theme.MainActivityGold
import per.goweii.wanandroid.feature.main.activity.theme.MainActivityGreen
import per.goweii.wanandroid.feature.main.activity.theme.MainActivityPink
import per.goweii.wanandroid.feature.main.activity.theme.MainActivityRed

object LauncherIconManager {
    private val preferences by lazy { SharedPrefsStore(AppManager.app, "launcher_theme") }

    @JvmStatic
    var installationPending: Boolean
        get() = preferences.getBoolean("willInstall", false)
        set(value) {
            preferences.putBoolean("willInstall", value)
        }

    private fun component(context: Context, skin: Skin) = ComponentName(context, when (skin) {
        Skin.DEFAULT -> MainActivity::class.java
        Skin.VIOLET -> MainActivityRed::class.java
        Skin.TEAL -> MainActivityGreen::class.java
        Skin.ROSE -> MainActivityPink::class.java
        Skin.AMBER -> MainActivityGold::class.java
    })

    @JvmStatic
    fun isDefault(context: Context): Boolean {
        val state = context.packageManager.getComponentEnabledSetting(component(context, Skin.DEFAULT))
        return state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ||
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

    @JvmStatic
    fun update(context: Context, skin: Skin) {
        val pm = context.packageManager
        // Enable the destination first so a failed change leaves a working launcher.
        fun setEnabled(target: Skin, enabled: Boolean) {
            val name = component(context, target)
            val state = pm.getComponentEnabledSetting(name)
            val active = when (state) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> target == Skin.DEFAULT
                else -> state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            if (active == enabled) return
            val next = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            pm.setComponentEnabledSetting(name, next, PackageManager.DONT_KILL_APP)
        }
        try {
            setEnabled(skin, true)
            Skin.entries.filterNot { it == skin }.forEach { setEnabled(it, false) }
        } catch (e: RuntimeException) {
            Log.w("LauncherIconManager", "Could not switch launcher to $skin", e)
        }
    }
}
