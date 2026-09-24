package com.ryan.dev.common.startup

import android.app.Application
import android.content.Context
import androidx.startup.Initializer
import per.goweii.swipeback.SwipeBack
import per.goweii.swipeback.SwipeBackDirection

class SwipeBackInitializer: Initializer<Unit> {
    override fun create(context: Context) {
        SwipeBack.getInstance().init(context as Application)
        SwipeBack.getInstance().swipeBackDirection = SwipeBackDirection.RIGHT
        SwipeBack.getInstance().swipeBackTransformer = null
    }
    
    override fun dependencies(): List<Class<out Initializer<*>?>?>  = listOf(AppManagerInitializer::class.java)
}