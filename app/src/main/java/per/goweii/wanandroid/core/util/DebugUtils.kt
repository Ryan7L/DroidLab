package per.goweii.wanandroid.core.util

import android.text.TextUtils
import per.goweii.wanandroid.BuildConfig

/**
 * 调试模式判定工具（原 `DebugUtils.java` 的 Kotlin 化）。
 */
object DebugUtils {
    private val DEBUG: Boolean = BuildConfig.DEBUG && TextUtils.equals(BuildConfig.BUILD_TYPE, "debug")

    @JvmStatic
    fun isDebug(): Boolean = DEBUG
}
