package per.goweii.wanandroid.core.util.listener

import android.text.TextWatcher

/**
 * 空实现的 TextWatcher 基类（原 `SimpleTextWatcher.java` 的 Kotlin 化），子类仅需覆写 afterTextChanged。
 */
abstract class SimpleTextWatcher : TextWatcher {
    override fun beforeTextChanged(charSequence: CharSequence, i: Int, i1: Int, i2: Int) {}

    override fun onTextChanged(charSequence: CharSequence, i: Int, i1: Int, i2: Int) {}
}
