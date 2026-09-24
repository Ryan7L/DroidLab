package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.ryan.wanandroid.common.utils.UserUtils
import com.ryan.wanandroid.common.utils.listener.SimpleCallback
import com.ryan.wanandroid.core.init.CoreInit

class CoreInititializer: Initializer<Unit> {
    override fun create(context: Context) {
        CoreInit.getInstance().onGoLoginCallback = SimpleCallback { data ->
            UserUtils.getInstance().doIfLogin(data)
        }
    }
    
    override fun dependencies(): List<Class<out Initializer<*>?>?> =emptyList()
}