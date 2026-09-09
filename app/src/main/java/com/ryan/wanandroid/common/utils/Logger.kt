package com.ryan.wanandroid.common.utils


import com.elvishew.xlog.LogConfiguration
import com.elvishew.xlog.LogLevel
import com.elvishew.xlog.XLog
import com.elvishew.xlog.printer.AndroidPrinter
import com.elvishew.xlog.printer.Printer


object Logger {
    
    @JvmStatic
    var isDebug: Boolean = false
    private val logConfig = LogConfiguration.Builder().logLevel(
        if (isDebug) {
            LogLevel.ALL
        } else {
            LogLevel.NONE
        }
    ).tag(this::class.java.simpleName).enableThreadInfo() // 允许打印线程信息，默认禁止
        .enableStackTrace(5) // 允许打印深度为 2 的调用栈信息，默认禁止
        .enableBorder() // 允许打印日志边框，默认禁止
        .build()
    private val logPrinter = AndroidPrinter(true)
    
    /**
     * 初始化日志工具类
     * @param config LogConfiguration
     * @param printer Printer
     */
    fun initLog(config: LogConfiguration = logConfig, printer: Printer = logPrinter) {
        XLog.init(
            // 初始化 XLog
            config,  // 指定日志配置，如果不指定，会默认使用 new LogConfiguration.Builder().build()
            printer,  // 添加任意多的打印器。如果没有添加任何打印器，会默认使用 AndroidPrinter(Android)/ConsolePrinter(java)
        )
    }
    
}
typealias logger = XLog