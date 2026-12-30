package per.goweii.wanandroid.core.ext

import android.content.ClipData
import android.content.ClipboardManager
import androidx.core.content.getSystemService
import per.goweii.wanandroid.app.runtime.AppManager

/**
 * 复制文本到系统剪贴板。
 */
fun copyText(text: CharSequence) {
    val clipboard = AppManager.app.getSystemService<ClipboardManager>() ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("text", text))
}

/**
 * 读取系统剪贴板首项文本；无内容或不可用时返回空串。
 */
fun readClipboardPrimaryText(): String {
    val clipboard = AppManager.app.getSystemService<ClipboardManager>() ?: return ""
    val clip = clipboard.primaryClip ?: return ""
    if (clip.itemCount <= 0) return ""
    return clip.getItemAt(0)?.text?.toString().orEmpty()
}
