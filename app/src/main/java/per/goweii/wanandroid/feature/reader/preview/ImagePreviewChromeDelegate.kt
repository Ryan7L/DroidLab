package per.goweii.wanandroid.feature.reader.preview

import android.app.Activity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.crayon.web.reader.ReaderImageItem
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityImagePreviewBinding

/**
 * 图片预览的缩略图条与页码/标题文案（原 setupThumbnails 与 updatePageChrome）。
 *
 * 只持有 Activity 的 binding 与读取当前 items 的回调，不进入全局单例；
 * 缩略图点击仍通过回调回到 Activity 的 ViewPager2。
 */
class ImagePreviewChromeDelegate(
    private val activity: Activity,
    private val binding: ActivityImagePreviewBinding,
    private val images: () -> List<ReaderImageItem>,
    private val isMultiImage: () -> Boolean,
    private val articleTitle: () -> String,
    private val initialIndex: () -> Int,
) {
    /** 多图时初始化缩略图条并返回 Adapter，供 Activity 在翻页时调用 `select`；单图返回 null。 */
    internal fun setupThumbnails(onThumbClick: (Int) -> Unit): ImagePreviewActivity.ImageThumbAdapter? {
        binding.rvThumbnails.isVisible = isMultiImage()
        if (!isMultiImage()) return null
        val adapter = ImagePreviewActivity.ImageThumbAdapter(
            items = images(),
            initialSelected = initialIndex(),
            onClick = onThumbClick,
        )
        binding.rvThumbnails.layoutManager = LinearLayoutManager(activity, RecyclerView.HORIZONTAL, false)
        binding.rvThumbnails.adapter = adapter
        binding.rvThumbnails.scrollToPosition(initialIndex())
        return adapter
    }

    fun updatePageChrome(position: Int) {
        val item = images().getOrNull(position) ?: return
        val multi = isMultiImage()

        if (multi) {
            binding.tvImageCounter.text =
                activity.getString(R.string.image_preview_counter_format, position + 1, images().size)
            binding.btnPrevImage.isEnabled = position > 0
            binding.btnPrevImage.alpha = if (position > 0) 1f else 0.35f
            binding.btnNextImage.isEnabled = position < images().lastIndex
            binding.btnNextImage.alpha = if (position < images().lastIndex) 1f else 0.35f
        }

        val titleText = item.alt.ifBlank {
            item.caption.ifBlank {
                articleTitle().ifBlank { activity.getString(R.string.image_preview_default_title) }
            }
        }
        binding.tvImageTitle.text = titleText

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
