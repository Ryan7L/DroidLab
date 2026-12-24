package per.goweii.wanandroid.feature.web.delegate

import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.databinding.ActivityWebBinding

/**
 * WebActivity 地址栏的聚焦与按钮状态。
 *
 * 负责编辑框提交/焦点监听、焦点切换时阅读/跳转按钮显隐与输入法、地址栏文本回显，
 * 以及前进/后退图标状态。数据由 Activity 的回调与 WebViewModel 状态提供，行为与原实现一致。
 */
class WebAddressBarDelegate(
    private val binding: ActivityWebBinding,
    private val activeUrl: () -> String,
    private val activeTitle: () -> String,
    private val onSubmit: () -> Unit,
    private val onQuickDialogShow: () -> Unit,
    private val onQuickDialogDismiss: () -> Unit,
) {
    val editor get() = binding.ab.etTitle

    /** 绑定编辑框的提交与焦点监听（替代原 setupControls 中对应的两个监听器）。 */
    fun bindInputs() {
        editor.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                onSubmit()
                true
            } else {
                false
            }
        }
        editor.setOnFocusChangeListener { _, hasFocus ->
            applyFocus(hasFocus)
        }
    }

    private fun applyFocus(hasFocus: Boolean) {
        binding.ab.ivReader.isVisible = !hasFocus
        binding.ab.ivInto.isVisible = hasFocus
        updateAddressBarText(hasFocus)
        if (hasFocus) {
            InputMethodUtils.show(editor)
            onQuickDialogShow()
        } else {
            InputMethodUtils.hide(editor)
            onQuickDialogDismiss()
        }
    }

    fun updateAddressBarText(hasFocus: Boolean) {
        val url = activeUrl()
        val title = activeTitle()
        editor.tag = url
        editor.setText(if (hasFocus) url else title.ifBlank { url })
    }

    /** 按 uiState 回显当前标题/URL；只在编辑框没有焦点时覆盖。 */
    fun renderFromState(currentTitle: String, currentUrl: String) {
        if (!editor.hasFocus()) {
            val displayText = currentTitle.ifBlank { currentUrl }
            if (editor.text?.toString() != displayText) {
                editor.setText(displayText)
            }
            editor.tag = currentUrl
        }
    }

    fun renderHistory(canGoBack: Boolean, canGoForward: Boolean) {
        binding.ivBack.setImageResource(if (canGoBack) R.drawable.ic_back else R.drawable.ic_close)
        setForwardEnabled(canGoForward)
    }

    fun setForwardEnabled(enabled: Boolean) {
        switchIconEnable(binding.ivForward, enabled)
    }

    private fun switchIconEnable(view: View, enable: Boolean) {
        view.isEnabled = enable
        view.alpha = if (enable) 1.0f else 0.382f
    }
}
