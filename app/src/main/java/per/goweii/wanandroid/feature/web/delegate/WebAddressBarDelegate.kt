package per.goweii.wanandroid.feature.web.delegate

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.net.toUri
import androidx.core.view.isVisible
import per.goweii.wanandroid.core.ext.hideSoftInput
import per.goweii.wanandroid.core.ext.showSoftInput
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.ActivityWebBinding
import per.goweii.wanandroid.ui.motion.MotionFraction
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * WebActivity 单行地址栏的聚焦、格式化和按钮状态。
 *
 * 负责编辑框提交/焦点监听、焦点切换时刷新/跳转按钮显隐与输入法、
 * 未聚焦时地址胶囊域名加粗高亮、HTTPS 锁图标着色，以及底栏后退/前进状态。
 */
class WebAddressBarDelegate(
    private val binding: ActivityWebBinding,
    private val activeUrl: () -> String,
    private val activeTitle: () -> String,
    private val onSubmit: () -> Unit,
) {
    val editor get() = binding.etTitle
    
    private val motion = UiMotion(binding.root.context)
    private val focus = MotionFraction(motion, 0f) { p ->
        binding.ivRefresh.isVisible = p < 1f
        binding.ivInto.isVisible = p > 0f
        binding.ivRefresh.alpha = 1f - p
        binding.ivInto.alpha = p
        binding.ivInto.scaleX = 0.9f + 0.1f * p
        binding.ivInto.scaleY = binding.ivInto.scaleX
    }
    private var lastFormattedUrl: String? = null
    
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
        binding.ivRefresh.isEnabled = !hasFocus
        binding.ivInto.isEnabled = hasFocus
        binding.ivRefresh.isClickable = !hasFocus
        binding.ivInto.isClickable = hasFocus
        val hidden = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        binding.ivRefresh.importantForAccessibility =
            if (hasFocus) hidden else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        binding.ivInto.importantForAccessibility =
            if (hasFocus) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO else hidden
        if (hasFocus) binding.ivInto.bringToFront() else binding.ivRefresh.bringToFront()
        focus.moveTo(if (hasFocus) 1f else 0f, animate = editor.isLaidOut)
        lastFormattedUrl = null
        updateAddressBarText()
        if (hasFocus) {
            editor.selectAll()
            editor.showSoftInput()
        } else {
            editor.hideSoftInput()
        }
    }
    
    fun updateAddressBarText() {
        val url = activeUrl()
        val title = activeTitle()
        editor.tag = url
        if (editor.hasFocus()) {
            val editableUrl = url.ifBlank { title }
            if (editor.text?.toString() != editableUrl) {
                editor.setText(editableUrl)
            }
        } else {
            applyFormattedDisplayUrl(url.ifBlank { title })
        }
        updateSecurityIcon(url)
    }
    
    /** 按 uiState 回显当前地址胶囊；只在编辑框没有焦点时覆盖地址栏文本。 */
    fun renderFromState(currentTitle: String, currentUrl: String) {
        updateSecurityIcon(currentUrl)
        if (!editor.hasFocus()) {
            editor.tag = currentUrl
            applyFormattedDisplayUrl(currentUrl.ifBlank { currentTitle })
        }
    }
    
    fun renderHistory(canGoBack: Boolean, canGoForward: Boolean) {
        switchIconEnable(binding.ivBack, canGoBack)
        switchIconEnable(binding.ivForward, canGoForward)
    }
    
    fun setForwardEnabled(enabled: Boolean) {
        switchIconEnable(binding.ivForward, enabled)
    }
    
    fun animateRefreshSpin() {
        val refresh = binding.ivRefresh
        refresh.animate().cancel()
        if (!motion.enabled) {
            refresh.rotation = 0f
            return
        }
        refresh.rotation %= 360f
        refresh.animate().rotation(360f).setDuration(motion.medium).setInterpolator(motion.standard)
            .start()
    }
    
    fun settle() {
        focus.finish()
        binding.ivRefresh.animate().cancel()
        binding.ivRefresh.rotation = 0f
        listOf(binding.ivBack, binding.ivForward).forEach {
            it.animate().cancel()
            it.alpha = if (it.isEnabled) 1f else 0.36f
        }
    }
    
    private fun applyFormattedDisplayUrl(url: String) {
        if (lastFormattedUrl == url) return
        lastFormattedUrl = url
        val formatted = formatDisplayUrl(url)
        editor.setText(formatted)
        editor.setSelection(0)
    }
    
    /** 未聚焦时隐藏 scheme，并将域名部分以 `colorOnSurface` 加粗突出显示。 */
    private fun formatDisplayUrl(url: String): CharSequence {
        if (url.isBlank()) return ""
        val uri = runCatching { url.toUri() }.getOrNull()
        val host = uri?.host?.takeIf { it.isNotBlank() } ?: return url
        val stripped = url.replaceFirst(Regex("^https?://", RegexOption.IGNORE_CASE), "")
        val hostIndex = stripped.indexOf(host, ignoreCase = true)
        if (hostIndex < 0) return stripped
        val hostEnd = (hostIndex + host.length).coerceAtMost(stripped.length)
        val onSurface = editor.themeColor(com.google.android.material.R.attr.colorOnSurface)
        return SpannableStringBuilder(stripped).apply {
            setSpan(StyleSpan(Typeface.BOLD), hostIndex, hostEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(
                ForegroundColorSpan(onSurface),
                hostIndex,
                hostEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }
    
    private fun updateSecurityIcon(url: String) {
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val tintAttr = if (isHttps) {
            androidx.appcompat.R.attr.colorPrimary
        } else {
            com.google.android.material.R.attr.colorOnSurfaceVariant
        }
        binding.ivSecurity.imageTintList =
            ColorStateList.valueOf(binding.ivSecurity.themeColor(tintAttr))
    }
    
    private fun switchIconEnable(view: View, enable: Boolean) {
        val target = if (enable) 1f else 0.36f
        if (view.isEnabled == enable && view.isLaidOut) return
        view.isEnabled = enable
        view.animate().cancel()
        if (view.isLaidOut && motion.enabled) {
            view.animate().alpha(target).setDuration(motion.short).setInterpolator(motion.standard)
                .start()
        } else {
            view.alpha = target
        }
    }
}
