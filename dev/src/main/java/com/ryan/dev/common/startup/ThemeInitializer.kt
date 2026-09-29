package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.ryan.dev.utils.GrayFilterManager
import com.ryan.dev.utils.ThemeManager

/**
 * 主题系统初始化器 — 启动时初始化 [ThemeManager] 和 [GrayFilterManager]。
 */
class ThemeInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        ThemeManager.init(context)
        GrayFilterManager.init()
    }

    override fun dependencies(): List<Class<out Initializer<*>?>?> =
        listOf(AppManagerInitializer::class.java)
}
