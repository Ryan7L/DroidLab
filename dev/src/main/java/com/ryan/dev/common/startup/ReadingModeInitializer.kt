package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.ryan.wanandroid.core.web.wan.cache.ReadingModeManager

class ReadingModeInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        ReadingModeManager.setup()
    }
    
    override fun dependencies(): List<Class<out Initializer<*>?>?> = listOf(
        AppManagerInitializer::class.java, NetworkConfigInitializer::class.java
    )
}