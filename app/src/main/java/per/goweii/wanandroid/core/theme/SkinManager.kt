package per.goweii.wanandroid.core.theme

import android.app.Activity
import per.goweii.wanandroid.core.theme.recreate.RecreateAnimActivity
import per.goweii.wanandroid.app.runtime.ActivityStackManager
import per.goweii.wanandroid.core.config.ConfigUtils
import per.goweii.wanandroid.core.config.SettingUtils

object SkinManager {
    // Prefer explicit user selection; otherwise resolve the server-configured skin.
    @JvmStatic
    fun current(): Skin {
        val userKey = SettingUtils.getInstance().skinKey
        if (userKey.isNotEmpty()) {
            return Skin.from(userKey)
        }
        return Skin.from(ConfigUtils.getInstance().skinName)
    }

    @JvmStatic
    fun select(skin: Skin) {
        SettingUtils.getInstance().skinKey = skin.key ?: Skin.KEY_DEFAULT
    }

    @JvmStatic
    fun recreateActivities() {
        ActivityStackManager.recreateAllExcept(RecreateAnimActivity::class.java)
    }

    fun applyTo(activity: Activity) {
        current().overlay?.let { activity.theme.applyStyle(it, true) }
    }
}
