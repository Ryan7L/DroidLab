package per.goweii.wanandroid.core.ext

import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.core.content.getSystemService

/** 隐藏当前视图所在窗口的软键盘。 */
fun View.hideSoftInput() {
    context.getSystemService<InputMethodManager>()
        ?.hideSoftInputFromWindow(applicationWindowToken, 0)
}

/** 弹出软键盘并绑定至当前视图。 */
fun View.showSoftInput() {
    context.getSystemService<InputMethodManager>()
        ?.showSoftInput(this, 0)
}

/** 设置文本并将光标移动到末尾。 */
fun EditText.setTextWithSelection(text: CharSequence) {
    setText(text)
    setSelection(this.text?.length ?: 0)
}
