package com.crayon.droidlab.common.utils.log

import android.content.Context
import com.elvishew.xlog.LogConfiguration
import com.elvishew.xlog.LogLevel
import com.elvishew.xlog.XLog
import com.elvishew.xlog.flattener.PatternFlattener
import com.elvishew.xlog.printer.AndroidPrinter
import com.elvishew.xlog.printer.ConsolePrinter
import com.elvishew.xlog.printer.file.FilePrinter
import com.elvishew.xlog.printer.file.backup.FileSizeBackupStrategy2
import com.elvishew.xlog.printer.file.clean.FileLastModifiedCleanStrategy
import com.elvishew.xlog.printer.file.naming.DateFileNameGenerator
import java.io.File

object XLogManager {

    @Volatile
    private var isInitialized = false
    
    /**
     * 初始化 XLog
     *
     * @param context Application Context
     * @param config  日志配置
     * @param force   是否强制重新初始化，默认 false（已初始化则跳过）
     */
    fun init(context: Context, config: LogConfig = LogConfig(), force: Boolean = false) {
        if (isInitialized && !force) return

        val logConfig = LogConfiguration.Builder().tag(config.tag)
            .logLevel(if (config.enableLog) config.level else LogLevel.NONE).build()

        XLog.init(logConfig, *createPrinters(context, config))
        isInitialized = true
    }
    
    private fun createPrinters(
        context: Context,
        config: LogConfig
    ): Array<com.elvishew.xlog.printer.Printer> {
        val printers = mutableListOf<com.elvishew.xlog.printer.Printer>()
        
        if (config.enableConsole) {
            printers += ConsolePrinter()
        }
        
        if (config.enableAndroidLogcat) {
            printers += AndroidPrinter()
        }
        
        if (config.enableFile) {
            printers += createFilePrinter(context, config)
        }
        
        return printers.toTypedArray()
    }
    
    private fun createFilePrinter(context: Context, config: LogConfig): FilePrinter {
        val logDir = File(context.getExternalFilesDir(null) ?: context.filesDir, config.logDir)

        return FilePrinter.Builder(logDir.path)
            .fileNameGenerator(DateFileNameGenerator())
            .backupStrategy(FileSizeBackupStrategy2(config.maxFileSize, config.maxBackupCount))
            .cleanStrategy(FileLastModifiedCleanStrategy(config.logRetentionDays * 24 * 60 * 60 * 1000L))
            .flattener(PatternFlattener("{d yyyy-MM-dd HH:mm:ss.SSS} {l}/{t}: {m}"))
            .build()
    }
    
    data class LogConfig(
        val tag: String = "XLog",
        val level: Int = LogLevel.ALL,
        val enableLog: Boolean = true,
        val enableConsole: Boolean = true,
        val enableAndroidLogcat: Boolean = true,
        val enableFile: Boolean = false,
        val logDir: String = "logs",
        /** 单个日志文件最大大小（字节），默认 10MB */
        val maxFileSize: Long = 10 * 1024 * 1024L,
        /** 最大备份文件数量，默认 5 */
        val maxBackupCount: Int = 5,
        /** 日志文件保留天数，默认 7 天 */
        val logRetentionDays: Int = 7
    )
}
