package per.goweii.wanandroid.feature.reader.preview

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.crayon.web.reader.ReaderImageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.refactory.base.BaseBindingActivity
import per.goweii.refactory.ext.applySystemBarsPadding
import per.goweii.refactory.ext.dpToPx
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.ActivityImagePreviewBinding
import per.goweii.wanandroid.databinding.ItemImagePreviewPageBinding
import per.goweii.wanandroid.databinding.ItemImagePreviewThumbBinding
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 文章图片预览（单图 / 多图自适应）：
 * - 基于透明无系统弹窗动画主题 + 点击源图坐标缩放展开，消除弹窗跳变；
 * - 支持双指捏合缩放、双击/按钮 100%↔150% 切换、多图 ViewPager2 与缩略图条联动、下滑手势平滑关闭；
 * - 支持保存原图到相册与系统分享图片（基于 Glide 加载，待 Phase 5 再统一迁 Coil 3）。
 */
class ImagePreviewActivity : BaseBindingActivity<ActivityImagePreviewBinding>(ActivityImagePreviewBinding::inflate) {

    override val enableEdgeToEdgeByDefault: Boolean = true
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

        setupToolbar()
        setupPager()
        setupThumbnails()
        setupControls()
        setupBackHandling()
        updatePageChrome(currentIndex)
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
                    updatePageChrome(position)
                    updateZoomChip(findZoomViewAt(position)?.currentScale ?: ZoomableImageView.MIN_SCALE)
                    if (isMultiImage) {
                        thumbAdapter.select(position)
                        binding.rvThumbnails.smoothScrollToPosition(position)
                    }
                }
            },
        )
    }

    private fun setupThumbnails() {
        binding.rvThumbnails.isVisible = isMultiImage
        if (!isMultiImage) return

        thumbAdapter = ImageThumbAdapter(
            items = images,
            initialSelected = initialIndex,
            onClick = { position ->
                binding.vpImages.setCurrentItem(position, true)
            },
        )
        binding.rvThumbnails.layoutManager = LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
        binding.rvThumbnails.adapter = thumbAdapter
        binding.rvThumbnails.scrollToPosition(initialIndex)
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
        binding.btnSaveImage.setOnClickListener { saveCurrentImage() }
        binding.btnShareImage.setOnClickListener { shareCurrentImage() }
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

    private fun updatePageChrome(position: Int) {
        val item = images.getOrNull(position) ?: return

        if (isMultiImage) {
            binding.tvImageCounter.text = getString(R.string.image_preview_counter_format, position + 1, images.size)
            binding.btnPrevImage.isEnabled = position > 0
            binding.btnPrevImage.alpha = if (position > 0) 1f else 0.35f
            binding.btnNextImage.isEnabled = position < images.lastIndex
            binding.btnNextImage.alpha = if (position < images.lastIndex) 1f else 0.35f
        }

        val titleText = item.alt.ifBlank {
            item.caption.ifBlank {
                articleTitle.ifBlank { getString(R.string.image_preview_default_title) }
            }
        }
        binding.tvImageTitle.text = titleText

        val captionText = item.caption.ifBlank { item.alt }
        if (captionText.isNotBlank()) {
            binding.tvImageCaption.isVisible = true
            binding.tvImageCaption.text = if (isMultiImage) {
                getString(R.string.image_preview_caption_format, position + 1, captionText)
            } else {
                captionText
            }
        } else {
            binding.tvImageCaption.isVisible = false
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

    private fun saveCurrentImage() {
        if (isSavingOrSharing) return
        val item = images.getOrNull(currentIndex) ?: return
        isSavingOrSharing = true
        showHint(getString(R.string.image_preview_saving))

        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                downloadAndSaveToGallery(item.url)
            }
            isSavingOrSharing = false
            showHint(
                getString(
                    if (saved) R.string.image_preview_save_success else R.string.image_preview_save_failed,
                ),
            )
        }
    }

    private fun shareCurrentImage() {
        if (isSavingOrSharing) return
        val item = images.getOrNull(currentIndex) ?: return
        isSavingOrSharing = true

        lifecycleScope.launch {
            val cachedImage = withContext(Dispatchers.IO) {
                downloadToShareCache(item.url)
            }
            isSavingOrSharing = false
            if (cachedImage != null) {
                try {
                    val uri = FileProvider.getUriForFile(
                        this@ImagePreviewActivity,
                        "$packageName.fileprovider",
                        cachedImage.file,
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = cachedImage.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(shareIntent, getString(R.string.image_preview_share)))
                    return@launch
                } catch (_: Exception) {
                    // 文件分享失败时回退为纯链接分享
                }
            }
            shareImageUrlFallback(item.url)
        }
    }

    private fun shareImageUrlFallback(url: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        try {
            startActivity(Intent.createChooser(shareIntent, getString(R.string.image_preview_share)))
        } catch (_: ActivityNotFoundException) {
            ToastMaker.showShort(R.string.web_external_unavailable)
        }
    }

    private fun downloadImageBytes(urlString: String): DownloadedImage? = runCatching {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val contentType = connection.contentType?.substringBefore(';')?.trim()?.lowercase()
                ?.takeIf { it.startsWith("image/") }
                ?: inferMimeType(urlString)
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            DownloadedImage(bytes = bytes, mimeType = contentType)
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /** 下载原图并写入系统相册：Android 10+ 走 MediaStore `IS_PENDING` 原子写入，低版本落盘并通知媒体扫描。 */
    private fun downloadAndSaveToGallery(urlString: String): Boolean {
        val downloaded = downloadImageBytes(urlString) ?: return false
        val fileExtension = mimeToExtension(downloaded.mimeType)
        val fileName = "WanAndroid_${System.currentTimeMillis()}.$fileExtension"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, downloaded.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WanAndroid")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(downloaded.bytes)
                } ?: return false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                true
            } else {
                val targetDir = File(
                    getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: filesDir,
                    "WanAndroid",
                ).apply { mkdirs() }
                val targetFile = File(targetDir, fileName)
                FileOutputStream(targetFile).use { it.write(downloaded.bytes) }
                MediaScannerConnection.scanFile(
                    this,
                    arrayOf(targetFile.absolutePath),
                    arrayOf(downloaded.mimeType),
                    null,
                )
                true
            }
        }.getOrDefault(false)
    }

    /** 将图片下载至应用缓存目录，供 FileProvider 授权给系统分享目标。 */
    private fun downloadToShareCache(urlString: String): CachedShareImage? {
        val downloaded = downloadImageBytes(urlString) ?: return null
        val fileExtension = mimeToExtension(downloaded.mimeType)
        return runCatching {
            val shareCacheDir = File(cacheDir, "shared_images").apply { mkdirs() }
            val file = File(shareCacheDir, "share_${urlString.hashCode().toUInt()}.$fileExtension")
            FileOutputStream(file).use { it.write(downloaded.bytes) }
            CachedShareImage(file = file, mimeType = downloaded.mimeType)
        }.getOrNull()
    }

    private fun inferMimeType(url: String): String {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".png") -> "image/png"
            path.endsWith(".webp") -> "image/webp"
            path.endsWith(".gif") -> "image/gif"
            else -> "image/jpeg"
        }
    }

    private fun mimeToExtension(mimeType: String): String = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
    }

    private fun showHint(message: String) {
        if (message.isNotBlank()) {
            ToastMaker.showShort(message)
        }
    }

    private class DownloadedImage(
        val bytes: ByteArray,
        val mimeType: String,
    )

    private class CachedShareImage(
        val file: File,
        val mimeType: String,
    )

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
            Glide.with(imageView)
                .load(item.url)
                .transition(DrawableTransitionOptions.withCrossFade(160))
                .listener(
                    object : RequestListener<Drawable> {
                        override fun onLoadFailed(
                            e: GlideException?,
                            model: Any?,
                            target: Target<Drawable>,
                            isFirstResource: Boolean,
                        ): Boolean {
                            progress.isVisible = false
                            return false
                        }

                        override fun onResourceReady(
                            resource: Drawable,
                            model: Any,
                            target: Target<Drawable>?,
                            dataSource: DataSource,
                            isFirstResource: Boolean,
                        ): Boolean {
                            progress.isVisible = false
                            return false
                        }
                    },
                )
                .into(imageView)
        }

        override fun getItemCount(): Int = items.size
    }

    /** 底部多图缩略图导航条适配器。 */
    private class ImageThumbAdapter(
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
            Glide.with(holder.binding.ivThumb)
                .load(item.url)
                .transition(DrawableTransitionOptions.withCrossFade(120))
                .into(holder.binding.ivThumb)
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
