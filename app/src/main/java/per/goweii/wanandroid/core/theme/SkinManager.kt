package per.goweii.wanandroid.core.theme

import android.app.Activity
import android.content.Context
import androidx.annotation.StyleRes
import com.google.android.material.color.DynamicColors
import per.goweii.wanandroid.app.runtime.ActivityStackManager
import per.goweii.wanandroid.core.config.AppConfigStore
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.core.theme.recreate.RecreateAnimActivity

object SkinManager {
    // Prefer explicit user selection; otherwise resolve the server-configured skin.
    @JvmStatic
    fun current(): Skin {
        val userKey = SettingStore.getInstance().skinKey
        if (userKey.isNotEmpty()) {
            return Skin.from(userKey)
        }
        return Skin.from(AppConfigStore.getInstance().skinName)
    }
    
    @JvmStatic
    fun select(skin: Skin) {
        SettingStore.getInstance().skinKey = skin.key ?: Skin.KEY_DEFAULT
    }
    
    @JvmStatic
    fun isDynamicColorAvailable(): Boolean = DynamicColors.isDynamicColorAvailable()
    
    @JvmStatic
    fun isDynamicColorEnabled(): Boolean =
        isDynamicColorAvailable() && SettingStore.getInstance().isUseDynamicColor
    
    @JvmStatic
    fun setDynamicColorEnabled(enabled: Boolean) {
        SettingStore.getInstance().isUseDynamicColor = enabled
    }
    
    @JvmStatic
    @StyleRes
    fun currentOverlayRes(): Int = if (isDynamicColorEnabled()) 0 else (current().overlay ?: 0)
    
    @JvmStatic
    fun recreateActivities() {
        ActivityStackManager.recreateAllExcept(RecreateAnimActivity::class.java)
    }
    
    fun applyTo(activity: Activity, @StyleRes customOverlayRes: Int = 0) {
        when {
            customOverlayRes != 0 -> activity.theme.applyStyle(customOverlayRes, true)
            isDynamicColorEnabled() -> DynamicColors.applyToActivityIfAvailable(activity)
            else -> current().overlay?.let { activity.theme.applyStyle(it, true) }
        }
    }
    
    fun applyToContext(context: Context, @StyleRes customOverlayRes: Int = 0) {
        when {
            customOverlayRes != 0 -> context.theme.applyStyle(customOverlayRes, true)
            isDynamicColorEnabled() -> context.theme.applyStyle(
                com.google.android.material.R.style.ThemeOverlay_Material3_DynamicColors_DayNight,
                true,
            )
            
            else -> current().overlay?.let { context.theme.applyStyle(it, true) }
        }
    }
}
