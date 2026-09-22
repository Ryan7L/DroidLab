package com.crayon.droidlab.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.crayon.droidlab.common.utils.log.XLogManager

/**
 * App Startup：初始化 [XLogManager]
 *
 * 无依赖，与 AppManagerInitializer 并行执行。
 * 仅启用控制台打印，不写入文件。
 */
class XLogInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        XLogManager.init(context, XLogManager.LogConfig(
            enableFile = false,
            enableConsole = true,
            enableAndroidLogcat = true
        ))
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
