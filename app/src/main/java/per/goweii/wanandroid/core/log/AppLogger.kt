package per.goweii.wanandroid.core.log

import android.content.Context
import per.goweii.wanandroid.BuildConfig
import com.elvishew.xlog.LogConfiguration
import com.elvishew.xlog.LogLevel
import com.elvishew.xlog.Logger
import com.elvishew.xlog.XLog
import com.elvishew.xlog.flattener.ClassicFlattener
import com.elvishew.xlog.printer.AndroidPrinter
import com.elvishew.xlog.printer.Printer
import com.elvishew.xlog.printer.file.FilePrinter
import com.elvishew.xlog.printer.file.backup.FileSizeBackupStrategy2
import com.elvishew.xlog.printer.file.clean.FileLastModifiedCleanStrategy
import com.elvishew.xlog.printer.file.naming.DateFileNameGenerator
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 基于 xLog 的应用统一日志门面。
 *
 * 启动阶段由 `LoggerInitializer` 调用 [init] 完成初始化：
 * - Debug 模式：输出全部日志级别，启用线程信息、调用栈与边框，可选写入应用私有目录文件日志。
 * - Release 模式：仅保留 [w] / [e] 输出，[v] / [d] / [i] 惰性重载会跳过 Lambda 求值以避免字符串拼接开销。
 */
object AppLogger {

    private const val DEFAULT_TAG = "WanAndroid"
    private const val LOG_DIR_NAME = "logs"
    private const val MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024 // 5 MB
    private const val MAX_BACKUP_COUNT = 3
    private const val MAX_KEEP_MILLIS = 7L * 24 * 60 * 60 * 1000 // 7 天
    private const val MAX_CACHED_TAG_LOGGERS = 64

    @PublishedApi
    internal val initialized = AtomicBoolean(false)

    @PublishedApi
    @Volatile
    internal var isDebugEnabled: Boolean = false

    private val taggedLoggerCache = ConcurrentHashMap<String, Logger>()

    /**
     * 初始化 xLog（幂等，多次调用仅首次生效）。
     */
    fun init(
        context: Context,
        isDebug: Boolean = BuildConfig.DEBUG,
        enableFileLog: Boolean = isDebug,
        defaultTag: String = DEFAULT_TAG,
    ) {
        if (!initialized.compareAndSet(false, true)) return
        isDebugEnabled = isDebug

        val configBuilder = LogConfiguration.Builder()
            .logLevel(if (isDebug) LogLevel.ALL else LogLevel.WARN)
            .tag(defaultTag)

        if (isDebug) {
            configBuilder
                .enableThreadInfo()
                // 以 AppLogger 类名作为栈边界，确保调用栈定位到业务调用点而非封装内部
                .enableStackTrace(AppLogger::class.java.name, 2)
                .enableBorder()
        }

        val printers = buildList<Printer> {
            add(AndroidPrinter(true))
            if (enableFileLog) {
                val logDir = getLogDir(context).apply { mkdirs() }
                add(
                    FilePrinter.Builder(logDir.absolutePath)
                        .fileNameGenerator(DateFileNameGenerator())
                        .backupStrategy(FileSizeBackupStrategy2(MAX_FILE_SIZE_BYTES, MAX_BACKUP_COUNT))
                        .cleanStrategy(FileLastModifiedCleanStrategy(MAX_KEEP_MILLIS))
                        .flattener(ClassicFlattener())
                        .build(),
                )
            }
        }

        XLog.init(configBuilder.build(), *printers.toTypedArray())
    }

    /**
     * 获取应用私有日志目录（便于后续问题反馈或日志导出）。
     */
    fun getLogDir(context: Context): File {
        val appContext = context.applicationContext
        val baseDir = appContext.getExternalFilesDir(null) ?: appContext.filesDir
        return File(baseDir, LOG_DIR_NAME)
    }

    @JvmStatic
    @JvmOverloads
    fun v(message: String, tag: String? = null) {
        if (!initialized.get() || !isDebugEnabled) return
        resolveTaggedLogger(tag)?.v(message) ?: XLog.v(message)
    }

    /** 惰性重载：Release 模式下跳过 [message] 求值，避免无谓的字符串拼接。 */
    inline fun v(tag: String? = null, message: () -> String) {
        if (initialized.get() && isDebugEnabled) {
            v(message(), tag)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun d(message: String, tag: String? = null) {
        if (!initialized.get() || !isDebugEnabled) return
        resolveTaggedLogger(tag)?.d(message) ?: XLog.d(message)
    }

    /** 惰性重载：Release 模式下跳过 [message] 求值，避免无谓的字符串拼接。 */
    inline fun d(tag: String? = null, message: () -> String) {
        if (initialized.get() && isDebugEnabled) {
            d(message(), tag)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun i(message: String, tag: String? = null) {
        if (!initialized.get() || !isDebugEnabled) return
        resolveTaggedLogger(tag)?.i(message) ?: XLog.i(message)
    }

    /** 惰性重载：Release 模式下跳过 [message] 求值，避免无谓的字符串拼接。 */
    inline fun i(tag: String? = null, message: () -> String) {
        if (initialized.get() && isDebugEnabled) {
            i(message(), tag)
        }
    }

    /** 输出警告日志（Release 模式下同样生效）。 */
    @JvmStatic
    @JvmOverloads
    fun w(message: String, throwable: Throwable? = null, tag: String? = null) {
        if (!initialized.get()) return
        val taggedLogger = resolveTaggedLogger(tag)
        when {
            taggedLogger != null && throwable != null -> taggedLogger.w(message, throwable)
            taggedLogger != null -> taggedLogger.w(message)
            throwable != null -> XLog.w(message, throwable)
            else -> XLog.w(message)
        }
    }

    /** 输出错误日志（Release 模式下同样生效）。 */
    @JvmStatic
    @JvmOverloads
    fun e(message: String, throwable: Throwable? = null, tag: String? = null) {
        if (!initialized.get()) return
        val taggedLogger = resolveTaggedLogger(tag)
        when {
            taggedLogger != null && throwable != null -> taggedLogger.e(message, throwable)
            taggedLogger != null -> taggedLogger.e(message)
            throwable != null -> XLog.e(message, throwable)
            else -> XLog.e(message)
        }
    }

    fun json(json: String, tag: String? = null) {
        if (!initialized.get() || !isDebugEnabled) return
        resolveTaggedLogger(tag)?.json(json) ?: XLog.json(json)
    }

    fun xml(xml: String, tag: String? = null) {
        if (!initialized.get() || !isDebugEnabled) return
        resolveTaggedLogger(tag)?.xml(xml) ?: XLog.xml(xml)
    }

    private fun resolveTaggedLogger(tag: String?): Logger? {
        if (tag.isNullOrBlank()) return null
        taggedLoggerCache[tag]?.let { return it }
        val newLogger = XLog.tag(tag).build()
        // 限制缓存上限，防止动态 Tag 无界增长
        if (taggedLoggerCache.size < MAX_CACHED_TAG_LOGGERS) {
            taggedLoggerCache.putIfAbsent(tag, newLogger)
        }
        return newLogger
    }
}
