package per.goweii.wanandroid.domain.passcode

import androidx.core.net.toUri
import per.goweii.wanandroid.core.log.AppLogger

/**
 * 剪贴板链接与口令识别处理器（业务解析）。
 *
 * 平台剪贴板文本由构造参数提供，口令解析由 [PasscodeParser] 注入；页面反馈仍通过
 * [ProcessCallback] 回调。调用时机与去重规则保持不变。
 */
class CopiedTextProcessor(
    private val readClipboardText: () -> String,
    private val parsePasscode: (String) -> Passcode?,
    private val logIgnored: () -> Unit = { AppLogger.d("nothing", "CopiedTextProcessor") },
) {

    private var processCallback: ProcessCallback? = null
    private var lastCopiedText: String? = null
    private var currProcessText: String? = null

    fun processed() {
        val current = currProcessText
        if (current.isNullOrEmpty()) return
        lastCopiedText = current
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

    private fun isDiff(text: String): Boolean = lastCopiedText != text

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
