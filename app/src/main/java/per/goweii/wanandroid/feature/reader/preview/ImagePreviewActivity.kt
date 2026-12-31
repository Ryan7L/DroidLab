package per.goweii.wanandroid.feature.reader.preview

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import coil3.load
import coil3.request.crossfade
import com.crayon.web.reader.ReaderImageItem
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.dpToPx
import per.goweii.wanandroid.databinding.ActivityImagePreviewBinding
import per.goweii.wanandroid.databinding.ItemImagePreviewPageBinding
import per.goweii.wanandroid.databinding.ItemImagePreviewThumbBinding
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.MotionFraction
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.toast.ToastMaker
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 文章图片 M3 预览页（单图 / 多图自适应）：
 * - 基于透明无系统弹窗动画主题 + 点击源图坐标缩放展开；
 * - 支持双指捏合缩放、顶栏缩放胶囊 100%↔150% 切换、多图 ViewPager2 与缩略图条联动、下滑关闭；
 * - 底部提供保存图片、识别二维码、分享图片三个 M3 胶囊操作。
 */
class ImagePreviewActivity :
    BaseBindingActivity<ActivityImagePreviewBinding>(ActivityImagePreviewBinding::inflate) {
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    private var payloadKey: Long = INVALID_KEY
    private var images: List<ReaderImageItem> = emptyList()
    private var initialIndex: Int = 0
    private var currentIndex: Int = 0
    private var articleTitle: String = ""
    private var originRect: Rect? = null
    
    private var isChromeVisible: Boolean = true
    private var isDismissing: Boolean = false
    
    private lateinit var pagerAdapter: ImagePageAdapter
    private lateinit var thumbAdapter: ImageThumbAdapter
    private lateinit var chromeDelegate: ImagePreviewChromeDelegate
    private lateinit var saveShare: ImagePreviewSaveShareDelegate
    private val motion by lazy { UiMotion(this) }
    private val chrome by lazy { MotionFraction(motion, 1f) { renderScene() } }
    private val scene by lazy { MotionFraction(motion, 1f) { renderScene() } }
    private val pull by lazy { MotionFraction(motion, 0f) { renderScene() } }
    private var pullDistance = 0f
    private var originX = 0f
    private var originY = 0f
    private var originScale = 1f
    private var dismissAnimator: ValueAnimator? = null
    private val edgeOffset by lazy { dpToPx(8).toFloat() }
    
    private val isMultiImage: Boolean
        get() = images.size > 1
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 画廊固定深色表面 (#0F1218)，确保状态栏与导航栏图标始终为浅色高对比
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
            ?: intent.getStringExtra(EXTRA_SINGLE_URL_FALLBACK)?.takeIf { it.isNotBlank() }
                ?.let { url ->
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
        currentIndex =
            savedInstanceState?.getInt(STATE_POSITION, initialIndex)?.coerceIn(images.indices)
                ?: initialIndex
        articleTitle = payload.articleTitle?.trim().orEmpty()
        originRect = payload.originRect.takeIf { savedInstanceState == null }
        chromeDelegate = ImagePreviewChromeDelegate(
            activity = this,
            binding = binding,
            images = { images },
            isMultiImage = { isMultiImage },
            articleTitle = { articleTitle },
            initialIndex = { currentIndex },
        )
        saveShare = ImagePreviewSaveShareDelegate(
            activity = this,
            currentItem = { images.getOrNull(currentIndex) },
            showHint = ::showHint,
        )
        
        setupPager()
        chromeDelegate.setupThumbnails { position ->
            binding.vpImages.setCurrentItem(
                position,
                motion.enabled && abs(position - currentIndex) == 1
            )
        }?.let { thumbAdapter = it }
        setupControls()
        setupBackHandling()
        chromeDelegate.updatePageChrome(currentIndex)
        val layoutListener =
            View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> renderScene() }
        binding.appBar.addOnLayoutChangeListener(layoutListener)
        binding.llGalleryBottom.addOnLayoutChangeListener(layoutListener)
        binding.imagePreviewRoot.doOnPreDraw {
            if (!isDismissing) enterGallery(savedInstanceState == null)
        }
    }
    
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        originRect = null
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_POSITION, currentIndex)
        super.onSaveInstanceState(outState)
    }
    
    override fun onStop() {
        if (isDismissing) {
            dismissAnimator?.end()
        } else if (images.isNotEmpty()) {
            scene.finish()
            chrome.finish()
            pull.snap(0f)
        }
        super.onStop()
    }
    
    override fun onDestroy() {
        dismissAnimator?.removeAllListeners()
        dismissAnimator?.cancel()
        binding.vpImages.adapter = null
        if (isFinishing && payloadKey != INVALID_KEY) {
            ReaderPreviewPayloadStore.removeImages(payloadKey)
        }
        super.onDestroy()
    }
    
    private fun setupPager() {
        pagerAdapter = ImagePageAdapter(
            items = images,
            motion = motion,
            fitImage = ::fitImage,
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
        binding.vpImages.setCurrentItem(currentIndex, false)
        binding.vpImages.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    val previousIndex = currentIndex
                    currentIndex = position
                    if (previousIndex != position) {
                        findZoomViewAt(previousIndex)?.resetZoom(notify = false)
                    }
                    chromeDelegate.updatePageChrome(position)
                    renderScene()
                    updateZoomChip(
                        findZoomViewAt(position)?.currentScale ?: ZoomableImageView.MIN_SCALE
                    )
                    if (isMultiImage) {
                        thumbAdapter.select(position)
                        if (motion.enabled) binding.rvThumbnails.smoothScrollToPosition(position)
                        else binding.rvThumbnails.scrollToPosition(position)
                    }
                }
            },
        )
    }
    
    private fun setupControls() {
        binding.btnClose.setOnClickListener { animateDismiss(fromPull = false) }
        binding.btnPrevImage.isVisible = isMultiImage
        binding.btnNextImage.isVisible = isMultiImage
        
        binding.btnPrevImage.setOnClickListener {
            if (currentIndex > 0) {
                binding.vpImages.setCurrentItem(currentIndex - 1, motion.enabled)
            }
        }
        binding.btnNextImage.setOnClickListener {
            if (currentIndex < images.lastIndex) {
                binding.vpImages.setCurrentItem(currentIndex + 1, motion.enabled)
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
        binding.btnScanQr.setOnClickListener { saveShare.scanCurrentImageQrCode() }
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
    
    private fun updateZoomChip(scale: Float) {
        val percent = (scale * 100f).roundToInt()
        when {
            percent <= 105 -> binding.btnZoomToggle.setText(R.string.image_preview_zoom_100)
            abs(percent - 150) <= 6 -> binding.btnZoomToggle.setText(R.string.image_preview_zoom_150)
            else -> binding.btnZoomToggle.text =
                getString(R.string.image_preview_zoom_custom_format, percent)
        }
    }
    
    private fun fitImage(image: ZoomableImageView) {
        image.fitBetweenBars(
            binding.appBar.height * chrome.value,
            binding.llGalleryBottom.height * chrome.value
        )
    }
    
    private fun enterGallery(animate: Boolean) {
        if (!animate || !motion.enabled) {
            scene.snap(1f)
            return
        }
        val viewport = binding.vpImages
        val rect = originRect
        val shared = rect != null && !rect.isEmpty && viewport.width > 0 &&
                currentIndex == initialIndex && findZoomViewAt(currentIndex)?.drawable != null
        if (shared) {
            val location = IntArray(2)
            viewport.getLocationOnScreen(location)
            originScale = (rect.width().toFloat() / viewport.width).coerceIn(0.15f, 1f)
            originX = rect.exactCenterX() - location[0] - viewport.width / 2f
            originY = rect.exactCenterY() - location[1] - viewport.height / 2f -
                    (binding.appBar.height - binding.llGalleryBottom.height) * originScale / 2f
        } else {
            originRect = null
        }
        scene.snap(0f)
        scene.moveTo(1f, if (shared) motion.long else motion.medium, motion.enter)
    }
    
    /** 入场、下拉和工具栏只在这里合成。翻页更新按钮可用性，不单独覆盖透明度。 */
    private fun renderScene() {
        if (isDismissing) return
        val reveal = scene.value
        val drag = pull.value
        val bars = chrome.value
        val alpha = bars * reveal * (1f - drag * 2.2f).coerceAtLeast(0f)
        val scale = (originScale + (1f - originScale) * reveal) * (1f - drag * 0.18f)
        with(binding) {
            vpImages.translationX = originX * (1f - reveal)
            vpImages.translationY = originY * (1f - reveal) + pullDistance * drag
            vpImages.scaleX = scale
            vpImages.scaleY = scale
            vpImages.alpha = reveal
            viewGalleryScrim.alpha = reveal * (1f - drag * 0.78f)
            val offset = (1f - bars * reveal) * edgeOffset
            appBar.translationY = -offset
            llGalleryBottom.translationY = offset
            appBar.alpha = alpha
            llGalleryBottom.alpha = alpha
            val visibility = if (bars == 0f) View.INVISIBLE else View.VISIBLE
            appBar.visibility = visibility
            llGalleryBottom.visibility = visibility
            if (isMultiImage) {
                btnPrevImage.visibility = visibility
                btnNextImage.visibility = visibility
                btnPrevImage.alpha = alpha * if (currentIndex > 0) 1f else 0.35f
                btnNextImage.alpha = alpha * if (currentIndex < images.lastIndex) 1f else 0.35f
            }
            val pages = vpImages.getChildAt(0) as RecyclerView
            for (i in 0 until pages.childCount) {
                val holder =
                    pages.getChildViewHolder(pages.getChildAt(i)) as? ImagePageAdapter.PageViewHolder
                holder?.binding?.ivFullImage?.let(::fitImage)
            }
        }
    }
    
    private fun handlePullDismissUpdate(dragY: Float, progress: Float) {
        if (isDismissing) return
        if (scene.value != 1f) scene.finish()
        pullDistance = if (progress > 0f) dragY / progress else 0f
        pull.snap(progress)
    }
    
    private fun handlePullDismissEnd(shouldDismiss: Boolean) {
        if (isDismissing) return
        if (shouldDismiss) animateDismiss(fromPull = true)
        else pull.moveTo(0f, motion.exit, motion.standard)
    }
    
    private fun toggleChromeVisibility() {
        if (isDismissing) return
        isChromeVisible = !isChromeVisible
        WindowCompat.getInsetsController(window, window.decorView).apply {
            if (isChromeVisible) {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                show(WindowInsetsCompat.Type.systemBars())
            } else {
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        chrome.moveTo(if (isChromeVisible) 1f else 0f)
    }
    
    private fun animateDismiss(fromPull: Boolean) {
        if (isDismissing) return
        isDismissing = true
        scene.snap(scene.value)
        chrome.snap(chrome.value)
        pull.snap(pull.value)
        val viewport = binding.vpImages
        if (!motion.enabled || !viewport.isLaidOut) {
            finishWithoutAnimation()
            return
        }
        val shared = !fromPull && originRect != null && currentIndex == initialIndex &&
                chrome.value == 1f && findZoomViewAt(currentIndex)?.currentScale == ZoomableImageView.MIN_SCALE
        val startX = viewport.translationX
        val startY = viewport.translationY
        val startScale = viewport.scaleX
        val endX = if (shared) originX else startX
        val endY =
            if (shared) originY else startY + if (fromPull) dpToPx(48).toFloat() else edgeOffset
        val endScale = if (shared) originScale else startScale
        val layers = listOf(
            viewport, binding.viewGalleryScrim, binding.appBar, binding.llGalleryBottom,
            binding.btnPrevImage, binding.btnNextImage
        )
        val alphas = layers.map { it.alpha }
        dismissAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = motion.exit
            interpolator = motion.leave
            addUpdateListener {
                val p = it.animatedFraction
                viewport.translationX = startX + (endX - startX) * p
                viewport.translationY = startY + (endY - startY) * p
                viewport.scaleX = startScale + (endScale - startScale) * p
                viewport.scaleY = viewport.scaleX
                layers.forEachIndexed { i, layer -> layer.alpha = alphas[i] * (1f - p) }
            }
            doOnEnd { if (!isFinishing && !isDestroyed) finishWithoutAnimation() }
            start()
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
        val holder =
            recyclerView.findViewHolderForAdapterPosition(position) as? ImagePageAdapter.PageViewHolder
        return holder?.binding?.ivFullImage
    }
    
    private fun showHint(message: String) {
        if (message.isNotBlank()) {
            ToastMaker.showShort(message)
        }
    }
    
    private class ImagePageAdapter(
        private val items: List<ReaderImageItem>,
        private val motion: UiMotion,
        private val fitImage: (ZoomableImageView) -> Unit,
        private val onSingleTap: () -> Unit,
        private val onScaleChanged: (Int, Float) -> Unit,
        private val onPullDismissUpdate: (Float, Float) -> Unit,
        private val onPullDismissEnd: (Boolean) -> Unit,
    ) : RecyclerView.Adapter<ImagePageAdapter.PageViewHolder>() {
        
        class PageViewHolder(val binding: ItemImagePreviewPageBinding) :
            RecyclerView.ViewHolder(binding.root)
        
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
            
            fitImage(imageView)
            progress.isVisible = true
            imageView.load(item.url) {
                crossfade(if (motion.enabled) motion.short.toInt() else 0)
                listener(
                    onSuccess = { _, _ -> progress.isVisible = false },
                    onError = { _, _ -> progress.isVisible = false },
                )
            }
        }
        
        override fun getItemCount(): Int = items.size
    }
    
    internal class ImageThumbAdapter(
        private val items: List<ReaderImageItem>,
        initialSelected: Int,
        private val onClick: (Int) -> Unit,
    ) : RecyclerView.Adapter<ImageThumbAdapter.ThumbViewHolder>() {
        
        private var selectedPosition: Int = initialSelected
        
        class ThumbViewHolder(val binding: ItemImagePreviewThumbBinding) :
            RecyclerView.ViewHolder(binding.root)
        
        fun select(position: Int) {
            if (position == selectedPosition || position !in items.indices) return
            val previousPosition = selectedPosition
            selectedPosition = position
            notifyItemChanged(previousPosition, true)
            notifyItemChanged(position, true)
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
            renderSelection(holder, position)
            holder.binding.ivThumb.load(items[position].url) { crossfade(false) }
            holder.itemView.setOnClickListener {
                val adapterPosition = holder.bindingAdapterPosition
                if (adapterPosition != RecyclerView.NO_POSITION) onClick(adapterPosition)
            }
        }
        
        override fun onBindViewHolder(
            holder: ThumbViewHolder,
            position: Int,
            payloads: MutableList<Any>
        ) {
            if (payloads.isEmpty()) onBindViewHolder(holder, position) else renderSelection(
                holder,
                position
            )
        }
        
        private fun renderSelection(holder: ThumbViewHolder, position: Int) {
            val isSelected = position == selectedPosition
            holder.binding.thumbContainer.foreground = ContextCompat.getDrawable(
                holder.itemView.context,
                if (isSelected) R.drawable.bg_gallery_thumb_active else R.drawable.bg_gallery_thumb_normal,
            )
            holder.binding.ivThumb.alpha = if (isSelected) 1f else 0.72f
        }
        
        override fun getItemCount(): Int = items.size
    }
    
    companion object {
        private const val EXTRA_PAYLOAD_KEY = "extra_image_payload_key"
        private const val EXTRA_SINGLE_URL_FALLBACK = "extra_image_single_url_fallback"
        private const val EXTRA_ARTICLE_TITLE_FALLBACK = "extra_image_article_title_fallback"
        
        private const val INVALID_KEY = -1L
        private const val STATE_POSITION = "gallery_position"
        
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
                if (!articleTitle.isNullOrBlank()) putExtra(
                    EXTRA_ARTICLE_TITLE_FALLBACK,
                    articleTitle
                )
            }
        }
    }
}
