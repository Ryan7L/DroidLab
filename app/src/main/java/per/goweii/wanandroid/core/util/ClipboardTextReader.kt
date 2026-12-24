package per.goweii.wanandroid.core.util

import android.content.ClipboardManager
import android.content.Context

/**
 * 读取系统剪贴板首项文本的平台实现。
 *
 * 无剪贴板服务、无剪贴内容或空项时返回空字符串。
 */
object ClipboardTextReader {
    fun readPrimaryText(): String {
        val clipboardManager =
            Utils.getAppContext().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return ""
        val clip = clipboardManager.primaryClip ?: return ""
        if (clip.itemCount <= 0) return ""
        val text = clip.getItemAt(0)?.text ?: return ""
        return text.toString()
    }
}