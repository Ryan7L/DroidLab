package per.goweii.wanandroid.feature.reader.preview

import android.app.Activity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.crayon.web.reader.ReaderImageItem
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityImagePreviewBinding

/**
 * 图片预览的缩略图条与页码/标题文案（M3 画廊对齐版）。
 */
class ImagePreviewChromeDelegate(
    private val activity: Activity,
    private val binding: ActivityImagePreviewBinding,
    private val images: () -> List<ReaderImageItem>,
    private val isMultiImage: () -> Boolean,
    private val articleTitle: () -> String,
    private val initialIndex: () -> Int,
) {
    internal fun setupThumbnails(onThumbClick: (Int) -> Unit): ImagePreviewActivity.ImageThumbAdapter? {
        binding.rvThumbnails.isVisible = isMultiImage()
        if (!isMultiImage()) return null
        val adapter = ImagePreviewActivity.ImageThumbAdapter(
            items = images(),
            initialSelected = initialIndex(),
            onClick = onThumbClick,
        )
        binding.rvThumbnails.layoutManager = LinearLayoutManager(activity, RecyclerView.HORIZONTAL, false)
        binding.rvThumbnails.itemAnimator = null
        binding.rvThumbnails.adapter = adapter
        binding.rvThumbnails.scrollToPosition(initialIndex())
        return adapter
    }

    fun updatePageChrome(position: Int) {
        val item = images().getOrNull(position) ?: return
        val multi = isMultiImage()

        val titleText = item.alt.ifBlank {
            item.caption.ifBlank {
                articleTitle().ifBlank { activity.getString(R.string.image_preview_default_title) }
            }
        }
        if (multi) {
            val counter = activity.getString(R.string.image_preview_counter_format, position + 1, images().size)
            binding.tvImageHeader.text = "$counter · $titleText"
            binding.btnPrevImage.isEnabled = position > 0
            binding.btnNextImage.isEnabled = position < images().lastIndex
        } else {
            binding.tvImageHeader.text = titleText
        }

        val captionText = item.caption.ifBlank { item.alt }
        if (captionText.isNotBlank()) {
            binding.tvImageCaption.isVisible = true
            binding.tvImageCaption.text = if (multi) {
                activity.getString(R.string.image_preview_caption_format, position + 1, captionText)
            } else {
                captionText
            }
        } else {
            binding.tvImageCaption.isVisible = false
        }
    }
}
