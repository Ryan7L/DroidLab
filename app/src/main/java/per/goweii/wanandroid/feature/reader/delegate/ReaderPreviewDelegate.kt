package per.goweii.wanandroid.feature.reader.delegate

import android.app.Activity
import android.graphics.Rect
import androidx.core.app.ActivityOptionsCompat
import com.crayon.web.reader.ReaderImageItem
import com.crayon.web.reader.ReaderViewportRect
import kotlin.math.roundToInt
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityArticleBinding
import per.goweii.wanandroid.feature.reader.preview.CodePreviewActivity
import per.goweii.wanandroid.feature.reader.preview.ImagePreviewActivity

/**
 * 阅读页的代码/图片预览入口：构造 Intent、转场动画选项与视口坐标换算。
 *
 * 原 ReaderActivity.openCodePreview / openImagePreview / mapViewportRectToScreen 迁入；
 * 只持有 Activity、binding 与文章标题回调。
 */
class ReaderPreviewDelegate(
    private val activity: Activity,
    private val binding: ActivityArticleBinding,
    private val articleTitle: () -> String,
) {

    fun openCodePreview(code: String, language: String?, sectionTitle: String?) {
        if (code.isBlank()) return
        val intent = CodePreviewActivity.createIntent(
            context = activity,
            code = code,
            language = language,
            sectionTitle = sectionTitle,
            articleTitle = articleTitle(),
        )
        val options = ActivityOptionsCompat.makeCustomAnimation(
            activity,
            R.anim.preview_enter,
            R.anim.preview_hold,
        )
        activity.startActivity(intent, options.toBundle())
    }

    fun openImagePreview(
        images: List<ReaderImageItem>,
        index: Int,
        originRect: ReaderViewportRect?,
    ) {
        if (images.isEmpty()) return
        val screenRect = originRect?.let(::mapViewportRectToScreen)
        val intent = ImagePreviewActivity.createIntent(
            context = activity,
            images = images,
            initialIndex = index,
            articleTitle = articleTitle(),
            originRect = screenRect,
        )
        val options = ActivityOptionsCompat.makeCustomAnimation(activity, 0, 0)
        activity.startActivity(intent, options.toBundle())
    }

    private fun mapViewportRectToScreen(rect: ReaderViewportRect): Rect? {
        val container = binding.wc
        if (container.width <= 0 || container.height <= 0 || rect.viewportWidth <= 0f) return null
        val containerScreenLocation = IntArray(2)
        container.getLocationOnScreen(containerScreenLocation)
        val scale = container.width.toFloat() / rect.viewportWidth
        val left = (containerScreenLocation[0] + rect.left * scale).roundToInt()
        val top = (containerScreenLocation[1] + rect.top * scale).roundToInt()
        val right = (containerScreenLocation[0] + (rect.left + rect.width) * scale).roundToInt()
        val bottom = (containerScreenLocation[1] + (rect.top + rect.height) * scale).roundToInt()
        return if (right > left && bottom > top) Rect(left, top, right, bottom) else null
    }

}
