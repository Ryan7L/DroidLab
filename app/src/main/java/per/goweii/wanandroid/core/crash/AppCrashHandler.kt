package per.goweii.wanandroid.core.crash

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Process
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.core.log.AppLogger
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * 纯 Kotlin 全局未捕获异常处理器（替代 `ponyo-crash` 及传递依赖 `mars-xlog` 原生库）。
 *
 * - 仅在非 `:error_activity` 进程注册，防止崩溃展示页自身异常引发无限拉起循环；
 * - 将异常类型与格式化堆栈以安全截断的 `String` 传递至独立崩溃页进程，规避 `Throwable` 不可序列化或 Binder 超限问题；
 * - 提供 [restartApp] 从崩溃页干净重启应用主入口。
 */
object AppCrashHandler {
    
    private const val TAG = "AppCrashHandler"
    private const val ERROR_PROCESS_SUFFIX = ":error_activity"
    private const val MAX_STACK_TRACE_CHARS = 64 * 1024
    
    const val EXTRA_ERROR = "error"
    const val EXTRA_EXCEPTION_NAME = "exception_name"
    const val EXTRA_STACK_TRACE = "stack_trace"
    
    private val installed = AtomicBoolean(false)
    private val handlingCrash = AtomicBoolean(false)
    
    @Volatile
    private var crashActivityClass: Class<out Activity>? = null
    
    /** 注册全局未捕获异常处理器（幂等）。 */
    fun initialize(
        application: Application,
        activityClass: Class<out Activity>,
    ) {
        crashActivityClass = activityClass
        val processName = ProcessManager.getCurrentProcessName(application)
        if (processName.endsWith(ERROR_PROCESS_SUFFIX)) return
        if (!installed.compareAndSet(false, true)) return
        
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            handleUncaughtException(
                application = application,
                thread = thread,
                throwable = throwable,
                fallbackHandler = previousHandler,
            )
        }
    }
    
    /** 构造拉起崩溃页的 Intent，供单元测试直接校验序列化安全与截断行为。 */
    internal fun buildCrashIntent(
        context: Context,
        activityClass: Class<out Activity>,
        throwable: Throwable,
    ): Intent {
        val exceptionName = throwable::class.java.simpleName.ifBlank {
            throwable::class.java.name
        }
        val stackTrace = formatStackTrace(throwable)
        return Intent(context, activityClass).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(EXTRA_EXCEPTION_NAME, exceptionName)
            putExtra(EXTRA_STACK_TRACE, stackTrace)
        }
    }
    
    internal fun formatStackTrace(
        throwable: Throwable,
        maxChars: Int = MAX_STACK_TRACE_CHARS,
    ): String {
        val writer = StringWriter()
        throwable.printStackTrace(PrintWriter(writer))
        val full = writer.toString()
        return if (full.length <= maxChars) {
            full
        } else {
            full.take(maxChars) + "\n... (truncated ${full.length - maxChars} chars)"
        }
    }
    
    /** 从崩溃页重启应用主任务栈。 */
    fun restartApp(context: Context) {
        val appContext = context.applicationContext
        val launchIntent = appContext.packageManager
            .getLaunchIntentForPackage(appContext.packageName) ?: return
        val restartIntent = launchIntent.component?.let { component ->
            Intent.makeRestartActivityTask(component)
        } ?: launchIntent.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        appContext.startActivity(restartIntent)
    }
    
    private fun handleUncaughtException(
        application: Application,
        thread: Thread,
        throwable: Throwable,
        fallbackHandler: Thread.UncaughtExceptionHandler?,
    ) {
        if (!handlingCrash.compareAndSet(false, true)) {
            fallbackHandler?.uncaughtException(thread, throwable)
            return
        }
        AppLogger.e("Uncaught exception on thread ${thread.name}", throwable, tag = TAG)
        
        val targetActivity = crashActivityClass
        val launched = if (targetActivity != null) {
            runCatching {
                val intent = buildCrashIntent(application, targetActivity, throwable)
                application.startActivity(intent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        
        if (launched) {
            Process.killProcess(Process.myPid())
            exitProcess(10)
        } else {
            fallbackHandler?.uncaughtException(thread, throwable)
        }
    }
}
