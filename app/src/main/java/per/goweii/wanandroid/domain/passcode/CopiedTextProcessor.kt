package per.goweii.wanandroid.domain.passcode

import android.content.Context
import androidx.core.net.toUri
import com.crayon.web.util.ContentUtils
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.storage.SharedPrefsStore

/**
 * 已处理剪贴板内容哈希持久化契约（仅存储 SHA-256 摘要，不落盘剪贴板明文）。
 */
interface ProcessedClipboardStore {
    fun readLastProcessedHash(): String?
    fun writeLastProcessedHash(hash: String)
}

/** 进程内内存实现，供单元测试使用。 */
class InMemoryProcessedClipboardStore(
    private var lastHash: String? = null,
) : ProcessedClipboardStore {
    override fun readLastProcessedHash(): String? = lastHash
    override fun writeLastProcessedHash(hash: String) {
        lastHash = hash
    }
}

/** 基于 [SharedPrefsStore] 的持久化实现，跨冷启动避免同一玩口令/链接反复弹窗。 */
class SharedPrefsProcessedClipboardStore(
    context: Context,
    prefsName: String = PREFS_NAME,
) : ProcessedClipboardStore {
    private val prefs = SharedPrefsStore(context.applicationContext, prefsName)
    
    override fun readLastProcessedHash(): String? =
        prefs.getStringOrNull(KEY_LAST_PROCESSED_SHA256)?.takeIf { it.isNotBlank() }
    
    override fun writeLastProcessedHash(hash: String) {
        prefs.putString(KEY_LAST_PROCESSED_SHA256, hash)
    }
    
    private companion object {
        const val PREFS_NAME = "copied_text_processor"
        const val KEY_LAST_PROCESSED_SHA256 = "last_processed_sha256"
    }
}

/**
 * 剪贴板链接与口令识别处理器（业务解析）。
 *
 * 平台剪贴板文本由构造参数提供，口令解析由 [PasscodeParser] 注入；已处理内容的 SHA-256 哈希
 * 经 [processedStore] 持久化，确保相同玩口令或链接在应用重启后不会重复弹窗。
 */
class CopiedTextProcessor(
    private val readClipboardText: () -> String,
    private val parsePasscode: (String) -> Passcode?,
    private val processedStore: ProcessedClipboardStore = InMemoryProcessedClipboardStore(),
    private val logIgnored: () -> Unit = { AppLogger.d("nothing", "CopiedTextProcessor") },
) {
    
    private var processCallback: ProcessCallback? = null
    private var lastProcessedHash: String? = null
    private var hashLoadedFromStore: Boolean = false
    private var currProcessText: String? = null
    
    fun processed() {
        val current = currProcessText
        if (current.isNullOrEmpty()) return
        val hash = ContentUtils.sha256Hex(current)
        lastProcessedHash = hash
        hashLoadedFromStore = true
        processedStore.writeLastProcessedHash(hash)
    }
    
    fun setProcessCallback(callback: ProcessCallback?) {
        processCallback = callback
    }
    
    fun process() {
        val text = readClipboardText()
        currProcessText = text
        if (text.isNotEmpty() && isDiff(text)) {
            if (isLink(text)) {
                processCallback?.isLink(text)
                return
            }
            val passcode = parsePasscode(text)
            if (passcode != null) {
                processCallback?.isPasscode(passcode)
                return
            }
        }
        processCallback?.ignored()
        logIgnored()
    }
    
    private fun isDiff(text: String): Boolean {
        if (!hashLoadedFromStore) {
            lastProcessedHash = processedStore.readLastProcessedHash()
            hashLoadedFromStore = true
        }
        return lastProcessedHash != ContentUtils.sha256Hex(text)
    }
    
    private fun isLink(text: String): Boolean = runCatching {
        val scheme = text.toUri().scheme
        scheme == "http" || scheme == "https"
    }.getOrDefault(false)
    
    interface ProcessCallback {
        fun isLink(link: String)
        fun isPasscode(passcode: Passcode)
        fun ignored()
    }
}
