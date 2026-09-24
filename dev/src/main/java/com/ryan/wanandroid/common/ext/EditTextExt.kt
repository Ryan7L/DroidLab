package com.ryan.wanandroid.common.ext

import android.widget.EditText

/**
 * 设置文本内容并将光标移至末尾。
 * 解决 [setText] 默认将光标重置到位置 0 的问题。
 */
fun EditText.setTextWithSelection(text: CharSequence) {
    setText(text)
    setSelection(length()) // length() 等价于 getText().toString().length()
}