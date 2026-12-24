package per.goweii.wanandroid.feature.reader.preview

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import coil3.load
import coil3.request.crossfade
import com.crayon.web.reader.ReaderImageItem
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToInt
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.dpToPx
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.ActivityImagePreviewBinding
import per.goweii.wanandroid.databinding.ItemImagePreviewPageBinding
import per.goweii.wanandroid.databinding.ItemImagePreviewThumbBinding

/**
 * 文章图片预览（单图 / 多图自适应）：
 * - 基于透明无系统弹窗动画主题 + 点击源图坐标缩放展开，消除弹窗跳变；
 * - 支持双指捏合缩放、双击/按钮 100%↔150% 切换、多图 ViewPager2 与缩略图条联动、下滑手势平滑关闭；
 * - 支持保存原图到相册与系统分享图片（基于 Coil 3 加载）。
 */
class ImagePreviewActivity : BaseBindingActivity<ActivityImagePreviewBinding>(ActivityImagePreviewBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private var payloadKey: Long = INVALID_KEY
    private var images: List<ReaderImageItem> = emptyList()
    private var initialIndex: Int = 0
    private var currentIndex: Int = 0
    private var articleTitle: String = ""
    private var originRect: Rect? = null

    private var isChromeVisible: Boolean = true
    private var isDismissing: Boolean = false
    private var isSavingOrSharing: Boolean = false

    private lateinit var pagerAdapter: ImagePageAdapter
    private lateinit var thumbAdapter: ImageThumbAdapter
    private lateinit var chromeDelegate: ImagePreviewChromeDelegate
    private lateinit var saveShare: ImagePreviewSaveShareDelegate
    private val interpolator = FastOutSlowInInterpolator()

    private val isMultiImage: Boolean
        get() = images.size > 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 画廊固定深色表面 (#111520)，确保状态栏与导航栏图标始终为浅色高对比
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    override fun applyInsets() {
        binding.appBar.applySystemBarsPadding(left = true, top = true, right = true)
        binding.llGalleryBottom.applySystemBarsPadding(left = true, right = true, bottom = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        payloadKey = intent.getLongExtra(EXTRA_PAYLOAD_KEY, INVALID_KEY)
        val payload = ReaderPreviewPayloadStore.getImages(payloadKey)
            ?: intent.getStringExtra(EXTRA_SINGLE_URL_FALLBACK)?.takeIf { it.isNotBlank() }?.let { url ->
                ReaderPreviewPayloadStore.ImagePayload(
                    images = listOf(ReaderImageItem(url = url)),
                    initialIndex = 0,
                    articleTitle = intent.getStringExtra(EXTRA_ARTICLE_TITLE_FALLBACK),
                    originRect = null,
                )
            }

        if (payload == null || payload.images.isEmpty()) {
            finishWithoutAnimation()
            return
        }

        images = payload.images
        initialIndex = payload.initialIndex.coerceIn(0, images.lastIndex)
        currentIndex = initialIndex
        articleTitle = payload.articleTitle?.trim().orEmpty()
        originRect = payload.originRect
        chromeDelegate = ImagePreviewChromeDelegate(
            activity = this,
            binding = binding,
            images = { images },
            isMultiImage = { isMultiImage },
            articleTitle = { articleTitle },
            initialIndex = { initialIndex },
        )
        saveShare = ImagePreviewSaveShareDelegate(
            activity = this,
            currentItem = { images.getOrNull(currentIndex) },
            showHint = ::showHint,
        )

        setupToolbar()
        setupPager()
        chromeDelegate.setupThumbnails { position ->
            binding.vpImages.setCurrentItem(position, true)
        }?.let { thumbAdapter = it }
        setupControls()
        setupBackHandling()
        chromeDelegate.updatePageChrome(currentIndex)
        adjustViewportPaddingForBars()
        runSmoothEnterAnimation()
    }

    override fun onDestroy() {
        if (isFinishing && payloadKey != INVALID_KEY) {
            ReaderPreviewPayloadStore.removeImages(payloadKey)
        }
        super.onDestroy()
    }

    private fun setupToolbar() {
        binding.toolbar.navigationIcon?.mutate()?.let { icon ->
            DrawableCompat.setTint(icon, ContextCompat.getColor(this, R.color.gallery_on_surface))
            binding.toolbar.navigationIcon = icon
        }
        binding.toolbar.setNavigationOnClickListener { animateDismiss(fromPull = false) }
        binding.tvImageCounter.isVisible = isMultiImage
    }

    private fun setupPager() {
        pagerAdapter = ImagePageAdapter(
            items = images,
            onSingleTap = { toggleChromeVisibility() },
            onScaleChanged = { position, scale ->
                if (position == currentIndex) {
                    updateZoomChip(scale)
                }
            },
            onPullDismissUpdate = { dragY, progress -> handlePullDismissUpdate(dragY, progress) },
            onPullDismissEnd = { shouldDismiss -> handlePullDismissEnd(shouldDismiss) },
        )
        binding.vpImages.adapter = pagerAdapter
        binding.vpImages.offscreenPageLimit = 1
        binding.vpImages.setCurrentItem(initialIndex, false)
        binding.vpImages.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    val previousIndex = currentIndex
                    currentIndex = position
                    if (previousIndex != position) {
                        findZoomViewAt(previousIndex)?.resetZoom(notify = false)
                    }
                    chromeDelegate.updatePageChrome(position)
                    updateZoomChip(findZoomViewAt(position)?.currentScale ?: ZoomableImageView.MIN_SCALE)
                    if (isMultiImage) {
                        thumbAdapter.select(position)
                        binding.rvThumbnails.smoothScrollToPosition(position)
                    }
                }
            },
        )
    }

    private fun setupControls() {
        binding.btnPrevImage.isVisible = isMultiImage
        binding.btnNextImage.isVisible = isMultiImage

        binding.btnPrevImage.setOnClickListener {
            if (currentIndex > 0) {
                binding.vpImages.setCurrentItem(currentIndex - 1, true)
            }
        }
        binding.btnNextImage.setOnClickListener {
            if (currentIndex < images.lastIndex) {
                binding.vpImages.setCurrentItem(currentIndex + 1, true)
            }
        }
        binding.btnZoomToggle.setOnClickListener {
            val zoomView = findZoomViewAt(currentIndex) ?: return@setOnClickListener
            val target = if (zoomView.currentScale > 1.15f) {
                ZoomableImageView.MIN_SCALE
            } else {
                ZoomableImageView.DEFAULT_ZOOM_SCALE
            }
            zoomView.animateZoomTo(target)
        }
        binding.btnSaveImage.setOnClickListener { saveShare.saveCurrentImage() }
        binding.btnShareImage.setOnClickListener { saveShare.shareCurrentImage() }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    animateDismiss(fromPull = false)
                }
            },
        )
    }

    private fun adjustViewportPaddingForBars() {
        binding.appBar.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncViewportInsets()
        }
        binding.llGalleryBottom.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncViewportInsets()
        }
        binding.imagePreviewRoot.doOnPreDraw { syncViewportInsets() }
    }

    private fun syncViewportInsets() {
        if (!isChromeVisible) {
            binding.vpImages.updatePadding(top = 0, bottom = 0)
            return
        }
        val topBarHeight = binding.appBar.height
        val bottomBarHeight = binding.llGalleryBottom.height
        if (topBarHeight > 0 || bottomBarHeight > 0) {
            binding.vpImages.updatePadding(top = topBarHeight, bottom = bottomBarHeight)
            val zoomMarginBottom = bottomBarHeight + dpToPx(12)
            binding.btnZoomToggle.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = zoomMarginBottom
            }
        }
    }

    private fun updateZoomChip(scale: Float) {
        val percent = (scale * 100f).roundToInt()
        val iconRes: Int
        when {
            percent <= 105 -> {
                binding.btnZoomToggle.setText(R.string.image_preview_zoom_100)
                iconRes = R.drawable.ic_zoom_in
            }

            abs(percent - 150) <= 6 -> {
                binding.btnZoomToggle.setText(R.string.image_preview_zoom_150)
                iconRes = R.drawable.ic_zoom_out
            }

            else -> {
                binding.btnZoomToggle.text = getString(R.string.image_preview_zoom_custom_format, percent)
                iconRes = R.drawable.ic_zoom_out
            }
        }
        binding.btnZoomToggle.setCompoundDrawablesRelativeWithIntrinsicBounds(iconRes, 0, 0, 0)
    }

    /** 从点击源图的屏幕位置平滑放大展开至全屏；无源图坐标时以轻缩放淡入。 */
    private fun runSmoothEnterAnimation() {
        val slideOffset = dpToPx(20).toFloat()
        binding.viewGalleryScrim.alpha = 0f
        binding.appBar.alpha = 0f
        binding.appBar.translationY = -slideOffset
        binding.llGalleryBottom.alpha = 0f
        binding.llGalleryBottom.translationY = slideOffset
        binding.btnZoomToggle.alpha = 0f
        if (isMultiImage) {
            binding.btnPrevImage.alpha = 0f
            binding.btnNextImage.alpha = 0f
        }

        binding.imagePreviewRoot.doOnPreDraw {
            val rect = originRect
            val viewport = binding.vpImages
            if (rect != null && viewport.width > 0 && viewport.height > 0) {
                val viewportScreenLocation = IntArray(2)
                viewport.getLocationOnScreen(viewportScreenLocation)
                val viewportCenterX = viewportScreenLocation[0] + viewport.width / 2f
                val viewportCenterY = viewportScreenLocation[1] + viewport.height / 2f
                val startScale = (rect.width().toFloat() / viewport.width.toFloat()).coerceIn(0.28f, 0.96f)
                viewport.scaleX = startScale
                viewport.scaleY = startScale
                viewport.translationX = rect.exactCenterX() - viewportCenterX
                viewport.translationY = rect.exactCenterY() - viewportCenterY
                viewport.alpha = 0.25f
            } else {
                viewport.scaleX = 0.92f
                viewport.scaleY = 0.92f
                viewport.alpha = 0f
            }

            viewport.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .translationY(0f)
                .alpha(1f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(interpolator)
                .start()

            binding.viewGalleryScrim.animate()
                .alpha(1f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(interpolator)
                .start()

            binding.appBar.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(interpolator)
                .start()

            binding.llGalleryBottom.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(interpolator)
                .start()

            binding.btnZoomToggle.animate()
                .alpha(1f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(interpolator)
                .start()

            if (isMultiImage) {
                binding.btnPrevImage.animate()
                    .alpha(if (currentIndex > 0) 1f else 0.35f)
                    .setDuration(ENTER_DURATION_MS)
                    .setInterpolator(interpolator)
                    .start()
                binding.btnNextImage.animate()
                    .alpha(if (currentIndex < images.lastIndex) 1f else 0.35f)
                    .setDuration(ENTER_DURATION_MS)
                    .setInterpolator(interpolator)
                    .start()
            }
        }
    }

    /** 下拉关闭手势跟手反馈：同步缩小画面、衰减遮罩并加速淡出工具栏。 */
    private fun handlePullDismissUpdate(dragY: Float, progress: Float) {
        if (isDismissing) return
        val scale = (1f - progress * 0.24f).coerceIn(0.76f, 1f)
        binding.vpImages.translationY = dragY
        binding.vpImages.scaleX = scale
        binding.vpImages.scaleY = scale
        binding.viewGalleryScrim.alpha = (1f - progress * 0.78f).coerceIn(0.15f, 1f)

        val chromeAlpha = (1f - progress * 2.2f).coerceIn(0f, 1f)
        if (isChromeVisible) {
            binding.appBar.alpha = chromeAlpha
            binding.llGalleryBottom.alpha = chromeAlpha
            binding.btnZoomToggle.alpha = chromeAlpha
            if (isMultiImage) {
                binding.btnPrevImage.alpha = chromeAlpha * (if (currentIndex > 0) 1f else 0.35f)
                binding.btnNextImage.alpha = chromeAlpha * (if (currentIndex < images.lastIndex) 1f else 0.35f)
            }
        }
    }

    /** 结束下拉关闭手势：达标则触发退场动画，否则弹性回弹归位。 */
    private fun handlePullDismissEnd(shouldDismiss: Boolean) {
        if (isDismissing) return
        if (shouldDismiss) {
            animateDismiss(fromPull = true)
            return
        }
        binding.vpImages.animate()
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(SPRING_BACK_DURATION_MS)
            .setInterpolator(interpolator)
            .start()
        binding.viewGalleryScrim.animate()
            .alpha(1f)
            .setDuration(SPRING_BACK_DURATION_MS)
            .setInterpolator(interpolator)
            .start()
        if (isChromeVisible) {
            binding.appBar.animate().alpha(1f).setDuration(SPRING_BACK_DURATION_MS).start()
            binding.llGalleryBottom.animate().alpha(1f).setDuration(SPRING_BACK_DURATION_MS).start()
            binding.btnZoomToggle.animate().alpha(1f).setDuration(SPRING_BACK_DURATION_MS).start()
            if (isMultiImage) {
                binding.btnPrevImage.animate()
                    .alpha(if (currentIndex > 0) 1f else 0.35f)
                    .setDuration(SPRING_BACK_DURATION_MS)
                    .start()
                binding.btnNextImage.animate()
                    .alpha(if (currentIndex < images.lastIndex) 1f else 0.35f)
                    .setDuration(SPRING_BACK_DURATION_MS)
                    .start()
            }
        }
    }

    /** 单击切换沉浸态：滑出/滑入顶栏、底栏与翻页缩放浮层控件。 */
    private fun toggleChromeVisibility() {
        if (isDismissing) return
        isChromeVisible = !isChromeVisible
        syncViewportInsets()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            if (isChromeVisible) {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                show(WindowInsetsCompat.Type.systemBars())
            } else {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        val targetAlpha = if (isChromeVisible) 1f else 0f
        val topShift = if (isChromeVisible) 0f else -binding.appBar.height.toFloat().coerceAtLeast(1f)
        val bottomShift = if (isChromeVisible) 0f else binding.llGalleryBottom.height.toFloat().coerceAtLeast(1f)

        binding.appBar.animate()
            .alpha(targetAlpha)
            .translationY(topShift)
            .setDuration(CHROME_TOGGLE_DURATION_MS)
            .setInterpolator(interpolator)
            .start()

        binding.llGalleryBottom.animate()
            .alpha(targetAlpha)
            .translationY(bottomShift)
            .setDuration(CHROME_TOGGLE_DURATION_MS)
            .setInterpolator(interpolator)
            .start()

        binding.btnZoomToggle.animate()
            .alpha(targetAlpha)
            .setDuration(CHROME_TOGGLE_DURATION_MS)
            .start()
        binding.btnZoomToggle.isClickable = isChromeVisible

        if (isMultiImage) {
            binding.btnPrevImage.animate()
                .alpha(if (isChromeVisible) (if (currentIndex > 0) 1f else 0.35f) else 0f)
                .setDuration(CHROME_TOGGLE_DURATION_MS)
                .start()
            binding.btnNextImage.animate()
                .alpha(if (isChromeVisible) (if (currentIndex < images.lastIndex) 1f else 0.35f) else 0f)
                .setDuration(CHROME_TOGGLE_DURATION_MS)
                .start()
            binding.btnPrevImage.isClickable = isChromeVisible
            binding.btnNextImage.isClickable = isChromeVisible
        }
    }

    /** 执行画廊退场动效：未翻页且非下拉触发时回缩至原图坐标，否则原地缩淡或顺势下落退出。 */
    private fun animateDismiss(fromPull: Boolean) {
        if (isDismissing) return
        isDismissing = true

        val slideOffset = dpToPx(20).toFloat()
        binding.viewGalleryScrim.animate()
            .alpha(0f)
            .setDuration(EXIT_DURATION_MS)
            .setInterpolator(interpolator)
            .start()

        binding.appBar.animate()
            .alpha(0f)
            .translationY(-slideOffset)
            .setDuration(EXIT_DURATION_MS)
            .setInterpolator(interpolator)
            .start()

        binding.llGalleryBottom.animate()
            .alpha(0f)
            .translationY(slideOffset)
            .setDuration(EXIT_DURATION_MS)
            .setInterpolator(interpolator)
            .start()

        binding.btnZoomToggle.animate().alpha(0f).setDuration(120L).start()
        if (isMultiImage) {
            binding.btnPrevImage.animate().alpha(0f).setDuration(120L).start()
            binding.btnNextImage.animate().alpha(0f).setDuration(120L).start()
        }

        val viewport = binding.vpImages
        val rect = originRect
        val returnToOrigin = !fromPull && currentIndex == initialIndex &&
            rect != null && viewport.width > 0 && viewport.height > 0

        if (returnToOrigin) {
            val viewportScreenLocation = IntArray(2)
            viewport.getLocationOnScreen(viewportScreenLocation)
            val viewportCenterX = viewportScreenLocation[0] + viewport.width / 2f
            val viewportCenterY = viewportScreenLocation[1] + viewport.height / 2f
            val targetScale = (rect.width().toFloat() / viewport.width.toFloat()).coerceIn(0.28f, 0.96f)
            viewport.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .translationX(rect.exactCenterX() - viewportCenterX)
                .translationY(rect.exactCenterY() - viewportCenterY)
                .alpha(0f)
                .setDuration(EXIT_DURATION_MS)
                .setInterpolator(interpolator)
                .withEndAction { finishWithoutAnimation() }
                .start()
        } else {
            val exitTranslationY = if (fromPull) {
                viewport.translationY + dpToPx(72)
            } else {
                0f
            }
            viewport.animate()
                .scaleX(0.86f)
                .scaleY(0.86f)
                .translationY(exitTranslationY)
                .alpha(0f)
                .setDuration(EXIT_DURATION_MS)
                .setInterpolator(interpolator)
                .withEndAction { finishWithoutAnimation() }
                .start()
        }
    }

    @Suppress("DEPRECATION")
    private fun finishWithoutAnimation() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            overridePendingTransition(0, 0)
        }
    }

    private fun findZoomViewAt(position: Int): ZoomableImageView? {
        val recyclerView = binding.vpImages.getChildAt(0) as? RecyclerView ?: return null
        val holder = recyclerView.findViewHolderForAdapterPosition(position) as? ImagePageAdapter.PageViewHolder
        return holder?.binding?.ivFullImage
    }

    private fun showHint(message: String) {
        if (message.isNotBlank()) {
            ToastMaker.showShort(message)
        }
    }

    /** 画廊大图分页适配器，每页承载一个 [ZoomableImageView]。 */
    private class ImagePageAdapter(
        private val items: List<ReaderImageItem>,
        private val onSingleTap: () -> Unit,
        private val onScaleChanged: (Int, Float) -> Unit,
        private val onPullDismissUpdate: (Float, Float) -> Unit,
        private val onPullDismissEnd: (Boolean) -> Unit,
    ) : RecyclerView.Adapter<ImagePageAdapter.PageViewHolder>() {

        class PageViewHolder(val binding: ItemImagePreviewPageBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
            val binding = ItemImagePreviewPageBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )
            return PageViewHolder(binding)
        }

        override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
            val item = items[position]
            val imageView = holder.binding.ivFullImage
            val progress = holder.binding.progressImageLoading

            imageView.onSingleTap = onSingleTap
            imageView.onScaleChanged = { scale ->
                val adapterPosition = holder.bindingAdapterPosition
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    onScaleChanged(adapterPosition, scale)
                }
            }
            imageView.onPullDismissUpdate = onPullDismissUpdate
            imageView.onPullDismissEnd = onPullDismissEnd

            progress.isVisible = true
            imageView.load(item.url) {
                crossfade(160)
                listener(
                    onSuccess = { _, _ ->
                        progress.isVisible = false
                    },
                    onError = { _, _ ->
                        progress.isVisible = false
                    },
                )
            }
        }

        override fun getItemCount(): Int = items.size
    }

    /** 底部多图缩略图导航条适配器。 */
    internal class ImageThumbAdapter(
        private val items: List<ReaderImageItem>,
        initialSelected: Int,
        private val onClick: (Int) -> Unit,
    ) : RecyclerView.Adapter<ImageThumbAdapter.ThumbViewHolder>() {

        private var selectedPosition: Int = initialSelected

        class ThumbViewHolder(val binding: ItemImagePreviewThumbBinding) : RecyclerView.ViewHolder(binding.root)

        fun select(position: Int) {
            if (position == selectedPosition || position !in items.indices) return
            val previousPosition = selectedPosition
            selectedPosition = position
            notifyItemChanged(previousPosition)
            notifyItemChanged(position)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ThumbViewHolder {
            val binding = ItemImagePreviewThumbBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )
            return ThumbViewHolder(binding)
        }

        override fun onBindViewHolder(holder: ThumbViewHolder, position: Int) {
            val item = items[position]
            val isSelected = position == selectedPosition
            holder.binding.thumbContainer.foreground = ContextCompat.getDrawable(
                holder.itemView.context,
                if (isSelected) R.drawable.bg_gallery_thumb_active else R.drawable.bg_gallery_thumb_normal,
            )
            holder.binding.ivThumb.alpha = if (isSelected) 1f else 0.72f
            holder.binding.ivThumb.load(item.url) {
                crossfade(120)
            }
            holder.itemView.setOnClickListener {
                val adapterPosition = holder.bindingAdapterPosition
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    onClick(adapterPosition)
                }
            }
        }

        override fun getItemCount(): Int = items.size
    }

    companion object {
        private const val EXTRA_PAYLOAD_KEY = "extra_image_payload_key"
        private const val EXTRA_SINGLE_URL_FALLBACK = "extra_image_single_url_fallback"
        private const val EXTRA_ARTICLE_TITLE_FALLBACK = "extra_image_article_title_fallback"

        private const val INVALID_KEY = -1L
        private const val ENTER_DURATION_MS = 260L
        private const val EXIT_DURATION_MS = 210L
        private const val SPRING_BACK_DURATION_MS = 200L
        private const val CHROME_TOGGLE_DURATION_MS = 180L

        /** 构建图片预览 Intent：通过进程内缓存传递完整列表与源图坐标，单图 URL 作为兜底。 */
        fun createIntent(
            context: Context,
            images: List<ReaderImageItem>,
            initialIndex: Int = 0,
            articleTitle: String? = null,
            originRect: Rect? = null,
        ): Intent {
            val key = ReaderPreviewPayloadStore.putImages(
                ReaderPreviewPayloadStore.ImagePayload(
                    images = images,
                    initialIndex = initialIndex,
                    articleTitle = articleTitle,
                    originRect = originRect,
                ),
            )
            return Intent(context, ImagePreviewActivity::class.java).apply {
                putExtra(EXTRA_PAYLOAD_KEY, key)
                images.getOrNull(initialIndex)?.url?.let { putExtra(EXTRA_SINGLE_URL_FALLBACK, it) }
                if (!articleTitle.isNullOrBlank()) putExtra(EXTRA_ARTICLE_TITLE_FALLBACK, articleTitle)
            }
        }
    }
}
