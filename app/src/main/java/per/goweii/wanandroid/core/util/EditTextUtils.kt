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
    fun changeCursorColor(target: TextView, colorInt: Int) {
        try {
            val fCursorDrawableRes = TextView::class.java.getDeclaredField("mCursorDrawableRes")
            fCursorDrawableRes.isAccessible = true
            val mCursorDrawableRes = fCursorDrawableRes.getInt(target)
            val fEditor = TextView::class.java.getDeclaredField("mEditor")
            fEditor.isAccessible = true
            val editor = fEditor.get(target)
            val clazz = editor.javaClass
            val fCursorDrawable = clazz.getDeclaredField("mCursorDrawable")
            fCursorDrawable.isAccessible = true
            val drawables = arrayOfNulls<Drawable>(1)
            drawables[0] = ContextCompat.getDrawable(target.context, mCursorDrawableRes)
            drawables[0]?.setColorFilter(PorterDuffColorFilter(colorInt, PorterDuff.Mode.SRC_IN))
            fCursorDrawable.set(editor, drawables)
        } catch (ignored: Exception) {
        }
    }

    @JvmStatic
    fun setEditTextMaxLength(editText: EditText, length: Int) {
        editText.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(length))
    }

    @JvmStatic
    fun setEditTextDigitsKey(editText: EditText, keys: String) {
        editText.keyListener = DigitsKeyListener.getInstance(keys)
    }

    /**
     * 输入框划分分组，如银行卡号、邀请码等。
     *
     * @param editText   输入框
     * @param groupCount 每个分组的字符个数
     * @param separator  分割符号
     */
    @JvmStatic
    fun divideEditTextWithGroup(editText: EditText, groupCount: Int, separator: Char) {
        editText.addTextChangedListener(object : TextWatcher {
            var beforeTextLength = 0
            var onTextLength = 0
            var isChanged = false
            var cursorLocation = 0
            var tempChar: CharArray? = null
            val buffer = StringBuffer()
            var separatorNum = 0

            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
                beforeTextLength = s.length
                if (buffer.length > 0) {
                    buffer.delete(0, buffer.length)
                }
                separatorNum = 0
                for (i in 0 until s.length) {
                    if (s[i] == separator) {
                        separatorNum++
                    }
                }
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                onTextLength = s.length
                buffer.append(s.toString())
                if (onTextLength == beforeTextLength || onTextLength <= 3 || isChanged) {
                    isChanged = false
                    return
                }
                isChanged = true
            }

            override fun afterTextChanged(s: Editable) {
                if (isChanged) {
                    cursorLocation = editText.selectionEnd
                    var index = 0
                    while (index < buffer.length) {
                        if (buffer[index] == separator) {
                            buffer.deleteCharAt(index)
                        } else {
                            index++
                        }
                    }
                    index = 0
                    var separatorNum = 0
                    while (index < buffer.length) {
                        if ((index + 1) / (groupCount + 1) == 0) {
                            buffer.insert(index, separator)
                            separatorNum++
                        }
                        index++
                    }
                    if (separatorNum > this.separatorNum) {
                        cursorLocation += separatorNum - this.separatorNum
                    }
                    val chars = buffer.toString().toCharArray()
                    tempChar = chars
                    val str = buffer.toString()
                    if (cursorLocation > str.length) {
                        cursorLocation = str.length
                    } else if (cursorLocation < 0) {
                        cursorLocation = 0
                    }
                    editText.setText(str)
                    val editable = editText.text
                    Selection.setSelection(editable, cursorLocation)
                    isChanged = false
                }
            }
        })
    }

    @SuppressLint("SetTextI18n")
    @JvmStatic
    fun makeEditTextWithShowInputWordsNumber(inputEditText: EditText, numTextView: TextView, maxNum: Int) {
        numTextView.text = "${inputEditText.text.toString().length}/$maxNum"
        inputEditText.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(maxNum))
        inputEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(editable: Editable) {
                numTextView.text = "${editable.toString().length}/$maxNum"
            }
        })
    }

    @JvmStatic
    fun makeEditTextWithAmountInput(editText: EditText, minMoney: Float, allMoney: Float) {
        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                var cs = s
                if (cs.toString().contains(".")) {
                    if (cs.length - 1 - cs.toString().indexOf(".") > 2) {
                        cs = cs.toString().subSequence(0, cs.toString().indexOf(".") + 3)
                        editText.setText(cs)
                        editText.setSelection(cs.length)
                    }
                    if ("." == cs.toString().trim()) {
                        cs = "0$cs"
                        editText.setText(cs)
                        editText.setSelection(2)
                    }
                    if (cs.toString().startsWith("0") && cs.toString().trim().length > 1) {
                        if ("." != cs.toString().substring(1, 2)) {
                            editText.setText(cs.subSequence(0, 1))
                            editText.setSelection(1)
                        }
                    }
                }
            }

            override fun afterTextChanged(s: Editable) {
                if ("" != s.toString() && "." != s.toString()) {
                    if (s.toString().toFloat() > allMoney) {
                        setTextWithSelection(editText, allMoney.toString())
                    }
                }
            }
        })
    }

    @JvmStatic
    fun setTextWithSelection(editText: EditText, text: CharSequence) {
        editText.setText(text)
        editText.setSelection(editText.text.toString().length)
    }

    @JvmStatic
    fun bindEditTextAndSubmitViewWithNotEmpty(submitView: View, vararg editTexts: EditText) {
        if (editTexts.isEmpty()) return
        for (editText in editTexts) {
            editText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}

                override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}

                override fun afterTextChanged(s: Editable) {
                    var allInputted = true
                    for (et in editTexts) {
                        if (TextUtils.isEmpty(et.text.toString().trim())) {
                            allInputted = false
                            break
                        }
                    }
                    if (allInputted) {
                        submitView.isEnabled = true
                        submitView.alpha = 1f
                    } else {
                        submitView.isEnabled = false
                        submitView.alpha = 0.6f
                    }
                }
            })
        }
    }
}
