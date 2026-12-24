package per.goweii.wanandroid.core.util

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import java.lang.ref.WeakReference

/**
 * 应用上下文与前台 Activity 持有工具（原 `Utils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object Utils {
    @SuppressLint("StaticFieldLeak")
    private var context: Context? = null
    private val activityLifecycleCallback = ActivityLifecycleCallbackImpl()

    @JvmStatic
    fun init(context: Context) {
        if (Utils.context == null) {
            Utils.context = context
            registerActivityLifecycleCallbacks()
        }
    }

    @JvmStatic
    fun getAppContext(): Context = context ?: throw RuntimeException("Not initialized")

    @JvmStatic
    fun getResumedActivity(): Activity? {
        if (context == null) {
            throw RuntimeException("Not initialized")
        }
        return activityLifecycleCallback.getResumedActivity()
    }

    private fun registerActivityLifecycleCallbacks() {
        val ctx = context ?: return
        if (ctx is Application) {
            ctx.registerActivityLifecycleCallbacks(activityLifecycleCallback)
        }
    }

    private class ActivityLifecycleCallbackImpl : Application.ActivityLifecycleCallbacks {
        private var resumedActivityRef: WeakReference<Activity>? = null

        fun getResumedActivity(): Activity? = resumedActivityRef?.get()

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

        override fun onActivityStarted(activity: Activity) {}

        override fun onActivityResumed(activity: Activity) {
            resumedActivityRef?.clear()
            resumedActivityRef = WeakReference(activity)
        }

        override fun onActivityPaused(activity: Activity) {}

        override fun onActivityStopped(activity: Activity) {}

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

        override fun onActivityDestroyed(activity: Activity) {
            if (resumedActivityRef?.get() == activity) {
                resumedActivityRef?.clear()
                resumedActivityRef = null
            }
        }
    }
}
