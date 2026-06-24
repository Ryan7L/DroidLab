package com.ryan.devdroid.common.utils

import android.app.Activity
import android.content.Context
import com.ryan.devdroid.common.manager.ActivityStackManager
import com.ryan.devdroid.common.manager.AppManager

/**
 * 全局应用上下文与当前 Activity 的持有者。
 *
 * 使用前须在 Application.onCreate() 中调用 [init]：
 * ```
 * AppContextHolder.init(this)
 * ```
 */
object AppContextHolder {
    
    
    /** 返回 Application Context，未初始化时抛出 [IllegalStateException]。 */
    val applicationContext: Context
        get() = run { AppManager.app }
    
    /**
     * 返回当前处于 resumed 状态的 Activity，若无则返回 null。
     * 未初始化时抛出 [IllegalStateException]。
     */
    val resumedActivity: Activity?
        get() = run { ActivityStackManager.topActivity }
}