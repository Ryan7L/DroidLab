package per.goweii.wanandroid.feature.main.activity

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.core.content.getSystemService
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.crash.AppCrashHandler
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.ActivityCrashBinding

/**
 * 全局崩溃日志展示页（独立 `:error_activity` 进程，M3 重构版，对齐 `m3_crashlog/screen.png`）。
 */
class CrashActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCrashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        SkinManager.applyToContext(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemeModeManager.applyMode(this)
        EdgeToEdgeUtils.setDarkStatusIcons(this, !ThemeModeManager.isDarkMode(this))
        binding = ActivityCrashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.llBottomActions.applySystemBarsPadding(left = true, right = true, bottom = true)

        binding.btnBack.setOnClickListener { exitProcessSafely() }
        binding.tvEnvBadge.text = "Android ${Build.VERSION.RELEASE}"
        binding.tvCrashTime.text = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date())
        binding.tvDeviceMeta.text =
            "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}"

        binding.tvCopyLog.setOnClickListener {
            getSystemService<ClipboardManager>()
                ?.setPrimaryClip(ClipData.newPlainText("error", binding.tvError.text))
            binding.tvCopyLog.setText(R.string.copied)
        }
        binding.btnExit.setOnClickListener { exitProcessSafely() }
        binding.btnRestart.setOnClickListener {
            AppCrashHandler.restartApp(applicationContext)
            finish()
            Process.killProcess(Process.myPid())
        }
        showLog()
    }

    private fun exitProcessSafely() {
        finish()
        Process.killProcess(Process.myPid())
        exitProcess(10)
    }

    private fun showLog() {
        val stackTrace = intent.getStringExtra(AppCrashHandler.EXTRA_STACK_TRACE)
        if (!stackTrace.isNullOrBlank()) {
            val name = intent.getStringExtra(AppCrashHandler.EXTRA_EXCEPTION_NAME)
                ?.takeIf { it.isNotBlank() }
                ?: getString(R.string.crash_unknown_error)
            binding.tvExceptionName.text = name
            binding.tvError.text = stackTrace.toDBC()
            return
        }
        val e = IntentCompat.getSerializableExtra(intent, AppCrashHandler.EXTRA_ERROR, Throwable::class.java) ?: return
        val exceptionName = e::class.java.simpleName.ifBlank { getString(R.string.crash_unknown_error) }
        binding.tvExceptionName.text = exceptionName
        val stringWriter = StringWriter()
        val printWriter = PrintWriter(stringWriter)
        e.printStackTrace(printWriter)
        binding.tvError.text = stringWriter.toString().toDBC()
    }

    private fun String.toDBC(): String {
        val c = this.toCharArray()
        for (i in c.indices) {
            if (c[i].code == 12288) {
                c[i] = 32.toChar()
                continue
            }
            if (c[i].code in 65281..65374) c[i] = (c[i] - 65248)
        }
        return String(c)
    }
}
