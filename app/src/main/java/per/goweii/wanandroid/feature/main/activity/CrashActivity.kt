package per.goweii.wanandroid.feature.main.activity

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Process
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess
import per.goweii.ponyo.crash.Crash
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.ActivityCrashBinding

class CrashActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCrashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemeModeManager.applyMode(this)
        EdgeToEdgeUtils.setDarkStatusIcons(this, !ThemeModeManager.isDarkMode(this))
        binding = ActivityCrashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding(left = true, top = true, right = true, bottom = true)
        binding.tvCopyLog.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("error", binding.tvError.text))
            binding.tvCopyLog.text = getString(R.string.copied)
        }
        binding.btnExit.setOnClickListener {
            finish()
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
        binding.btnRestart.setOnClickListener {
            Crash.restartApp(applicationContext)
            finish()
            Process.killProcess(Process.myPid())
        }
        showLog()
    }

    private fun showLog() {
        val e = IntentCompat.getSerializableExtra(intent, "error", Throwable::class.java) ?: return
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
