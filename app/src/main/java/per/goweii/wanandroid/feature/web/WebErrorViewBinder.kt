package per.goweii.wanandroid.feature.web

import android.view.View
import androidx.core.view.isVisible
import com.crayon.web.util.ContentUtils
import com.google.android.material.progressindicator.LinearProgressIndicator
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.LayoutWebErrorBinding
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * 网页与阅读页共用 M3 404/错误覆盖层绑定器。
 *
 * 按 HTTP 状态码（404/410、401/403、5xx）或网络错误自动匹配标题、说明与状态徽章，
 * 并统一提供「重新加载」与「外部浏览器打开」操作。
 */
object WebErrorViewBinder {

    fun hide(binding: LayoutWebErrorBinding) {
        if (!binding.root.isVisible) return
        binding.root.animate().cancel()
        binding.root.alpha = 1f
        binding.root.isVisible = false
    }

    fun show(
        binding: LayoutWebErrorBinding,
        statusCode: Int?,
        description: String,
        url: String,
        onRetry: () -> Unit,
        onOpenBrowser: (String) -> Unit,
    ) {
        val context = binding.root.context
        val root = binding.root
        if (!root.isVisible) {
            val wasLaidOut = (root.parent as? View)?.isLaidOut == true
            root.isVisible = true
            val motion = UiMotion(context)
            if (wasLaidOut && motion.enabled) {
                root.alpha = 0f
                root.animate().alpha(1f).setDuration(motion.short).setInterpolator(motion.standard).start()
            }
        }

        binding.tvWebErrorBadge.text = if (statusCode != null && statusCode >= 400) {
            context.getString(R.string.web_error_badge_http_fmt, statusCode)
        } else {
            context.getString(R.string.web_error_badge_network)
        }

        val (titleRes, descRes) = when {
            statusCode == 404 || statusCode == 410 ->
                R.string.web_error_404_title to R.string.web_error_404_desc
            statusCode == 401 || statusCode == 403 ->
                R.string.web_error_403_title to R.string.web_error_403_desc
            statusCode != null && statusCode in 500..599 ->
                R.string.web_error_5xx_title to R.string.web_error_5xx_desc
            else ->
                R.string.web_error_network_title to R.string.web_error_network_desc
        }

        binding.tvWebErrorTitle.setText(titleRes)
        binding.tvWebErrorDesc.text = if (statusCode == null && description.isNotBlank()) {
            description
        } else {
            context.getString(descRes)
        }

        val cleanUrl = url.trim()
        binding.tvWebErrorUrl.isVisible = cleanUrl.isNotEmpty()
        binding.tvWebErrorUrl.text = cleanUrl

        val canOpenExternally = ContentUtils.isHttpOrHttps(cleanUrl)
        binding.btnWebErrorBrowser.isVisible = canOpenExternally
        binding.btnWebErrorRetry.setOnClickListener { onRetry() }
        binding.btnWebErrorBrowser.setOnClickListener {
            if (canOpenExternally) onOpenBrowser(cleanUrl)
        }
    }
}

/** 新文档从当前进度直接起步，后续只向前补间。完成后仅淡出进度条。 */
internal fun LinearProgressIndicator.renderWebProgress(loading: Boolean, percent: Int) {
    val next = percent.coerceIn(5, 100)
    if (loading) {
        val starting = !isVisible || alpha < 1f
        animate().cancel()
        alpha = 1f
        isVisible = true
        if (starting || progress != next) {
            setProgressCompat(next, !starting && next > progress && UiMotion(context).enabled)
        }
    } else if (isVisible) {
        val motion = UiMotion(context)
        animate().cancel()
        if (!isLaidOut || !motion.enabled) {
            visibility = View.INVISIBLE
            alpha = 1f
        } else {
            animate().alpha(0f).setDuration(motion.short).setInterpolator(motion.standard)
                .withEndAction {
                    visibility = View.INVISIBLE
                    alpha = 1f
                }.start()
        }
    }
}
