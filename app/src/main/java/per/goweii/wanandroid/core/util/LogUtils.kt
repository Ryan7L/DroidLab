package per.goweii.wanandroid.core.util

import android.util.Log
import per.goweii.wanandroid.BuildConfig
import per.goweii.ponyo.log.LogBody
import per.goweii.ponyo.log.Ponlog

/**
 * Log 输出工具（原 `LogUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object LogUtils {
    private val DEBUGGABLE = BuildConfig.DEBUG

    private val sLogger: Ponlog.Logger = Ponlog.create().apply {
        setInvokeClass(LogUtils::class.java)
    }
    private val sPonLogger: Ponlog.Logger = Ponlog.create().apply {
        setAndroidLogPrinterEnable(false)
    }

    @JvmStatic
    fun httpi(msg: String) {
        if (!DEBUGGABLE) return
        sPonLogger.println(
            Ponlog.Level.INFO, "RxHttp",
            LogBody(System.currentTimeMillis(), Thread.currentThread().name, "", "", "", -1), msg,
        )
    }

    @JvmStatic
    fun httpe(msg: String) {
        if (!DEBUGGABLE) return
        sPonLogger.println(
            Ponlog.Level.ERROR, "RxHttp",
            LogBody(System.currentTimeMillis(), Thread.currentThread().name, "", "", "", -1), msg,
        )
    }

    @JvmStatic
    fun v(tag: String, msg: Any) = log(Log.VERBOSE, tag, msg)

    @JvmStatic
    fun d(tag: String, msg: Any) = log(Log.DEBUG, tag, msg)

    @JvmStatic
    fun i(tag: String, msg: Any) = log(Log.INFO, tag, msg)

    @JvmStatic
    fun w(tag: String, msg: Any) = log(Log.WARN, tag, msg)

    @JvmStatic
    fun e(tag: String, msg: Any) = log(Log.ERROR, tag, msg)

    @JvmStatic
    fun a(tag: String, msg: Any) = log(Log.ASSERT, tag, msg)

    private fun log(level: Int, tag: String, msg: Any) {
        if (!DEBUGGABLE) return
        when (level) {
            Log.VERBOSE -> sLogger.log(Ponlog.Level.VERBOSE, tag, msg)
            Log.DEBUG -> sLogger.log(Ponlog.Level.DEBUG, tag, msg)
            Log.INFO -> sLogger.log(Ponlog.Level.INFO, tag, msg)
            Log.WARN -> sLogger.log(Ponlog.Level.WARN, tag, msg)
            Log.ERROR -> sLogger.log(Ponlog.Level.ERROR, tag, msg)
            Log.ASSERT -> sLogger.log(Ponlog.Level.ASSERT, tag, msg)
        }
    }
}
