package per.goweii.wanandroid.core.util

import android.annotation.SuppressLint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.InputFilter
import android.text.Selection
import android.text.TextUtils
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * EditText 辅助工具（原 `EditTextUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object EditTextUtils {

    @JvmStatic
    fun setTextWithSelection(editText: EditText, text: CharSequence) {
        editText.setText(text)
        editText.setSelection(editText.text.toString().length)
    }

}
