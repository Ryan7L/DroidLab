package com.crayon.droidlab.common.utils.log

import com.elvishew.xlog.XLog

/**
 * 日志工具类
 *
 * 基于 xLog 封装，提供简洁的日志 API。
 * 使用前需调用 [XLogManager.init] 初始化。
 */
object Log {

    // ---- Verbose ----
    fun v(message: String) = XLog.v(message)
    fun v(tag: String, message: String) = XLog.tag(tag).v(message)
    inline fun v(lazyMessage: () -> String) = XLog.v(lazyMessage())
    inline fun v(tag: String, lazyMessage: () -> String) = XLog.tag(tag).v(lazyMessage())

    // ---- Debug ----
    fun d(message: String) = XLog.d(message)
    fun d(tag: String, message: String) = XLog.tag(tag).d(message)
    inline fun d(lazyMessage: () -> String) = XLog.d(lazyMessage())
    inline fun d(tag: String, lazyMessage: () -> String) = XLog.tag(tag).d(lazyMessage())

    // ---- Info ----
    fun i(message: String) = XLog.i(message)
    fun i(tag: String, message: String) = XLog.tag(tag).i(message)
    inline fun i(lazyMessage: () -> String) = XLog.i(lazyMessage())
    inline fun i(tag: String, lazyMessage: () -> String) = XLog.tag(tag).i(lazyMessage())

    // ---- Warn ----
    fun w(message: String) = XLog.w(message)
    fun w(tag: String, message: String) = XLog.tag(tag).w(message)
    fun w(message: String, throwable: Throwable) = XLog.w(message, throwable)
    fun w(tag: String, message: String, throwable: Throwable) = XLog.tag(tag).w(message, throwable)
    inline fun w(lazyMessage: () -> String) = XLog.w(lazyMessage())
    inline fun w(tag: String, lazyMessage: () -> String) = XLog.tag(tag).w(lazyMessage())

    // ---- Error ----
    fun e(message: String) = XLog.e(message)
    fun e(tag: String, message: String) = XLog.tag(tag).e(message)
    fun e(message: String, throwable: Throwable) = XLog.e(message, throwable)
    fun e(tag: String, message: String, throwable: Throwable) = XLog.tag(tag).e(message, throwable)
    inline fun e(lazyMessage: () -> String) = XLog.e(lazyMessage())
    inline fun e(tag: String, lazyMessage: () -> String) = XLog.tag(tag).e(lazyMessage())

    // ---- JSON ----
    fun json(json: String) = XLog.json(json)
    fun json(tag: String, json: String) = XLog.tag(tag).json(json)

    // ---- XML ----
    fun xml(xml: String) = XLog.xml(xml)
    fun xml(tag: String, xml: String) = XLog.tag(tag).xml(xml)

    // ---- Utility ----
    fun getStackTraceString(throwable: Throwable): String {
        return android.util.Log.getStackTraceString(throwable)
    }
}
