package per.goweii.wanandroid.utils

import android.content.ClipboardManager
import android.content.Context
import androidx.core.net.toUri
import per.goweii.wanandroid.di.appContainer
import per.goweii.wanandroid.domain.passcode.Passcode
import per.goweii.wanandroid.core.util.LogUtils
import per.goweii.wanandroid.core.util.Utils

/**
 * 剪贴板链接与口令识别处理器（Kotlin + [per.goweii.wanandroid.domain.passcode.PasscodeParser]）。
 */
class CopiedTextProcessor private constructor() {

    private val clipboardManager: ClipboardManager? =
        Utils.getAppContext().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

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
        val text = getPrimaryClipText()
        currProcessText = text
        if (text.isNotEmpty() && isDiff(text)) {
            if (isLink(text)) {
                processCallback?.isLink(text)
                return
            }
            val passcode = Utils.getAppContext().appContainer.passcodeParser.parse(text)
            if (passcode != null) {
                processCallback?.isPasscode(passcode)
                return
            }
        }
        processCallback?.ignored()
        LogUtils.d("CopiedTextProcessor", "nothing")
    }

    private fun getPrimaryClipText(): String {
        val clip = clipboardManager?.primaryClip ?: return ""
        if (clip.itemCount <= 0) return ""
        val text = clip.getItemAt(0)?.text ?: return ""
        return text.toString()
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

    companion object {
        private val instance = CopiedTextProcessor()

        @JvmStatic
        fun getInstance(): CopiedTextProcessor = instance
    }
}
