package per.goweii.wanandroid.core.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/**
 * 复制文本到系统剪贴板（原 `CopyUtils.java` 的 Kotlin 化）。
 * 沿用应用上下文，调用方无需持有 Context；使用 [ClipData] 替代废弃的 `setText`。
 */
fun copyText(text: CharSequence) {
    val clipboard = Utils.getAppContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("text", text))
}
