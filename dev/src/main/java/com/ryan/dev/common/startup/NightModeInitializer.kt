package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.ryan.wanandroid.common.utils.ActivityStackManager
import com.ryan.wanandroid.common.utils.ThemeManager

class NightModeInitializer: Initializer<Unit> {
    override fun create(context: Context) {
        ThemeManager.applyThemeMode(context)
        ActivityStackManager.addListener(onCreated = {activity ,bundle->
            val themeId = ThemeManager.getThemeStyleId()
            if (themeId > 0) {
                activity.setTheme(themeId)
            }
        })
    }
    
    override fun dependencies(): List<Class<out Initializer<*>?>?> = listOf(AppManagerInitializer::class.java)
}