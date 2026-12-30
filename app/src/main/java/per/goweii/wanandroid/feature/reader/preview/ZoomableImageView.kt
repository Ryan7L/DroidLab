package per.goweii.wanandroid.feature.reader.preview

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import androidx.appcompat.widget.AppCompatImageView
import per.goweii.wanandroid.ui.motion.UiMotion
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * R05 图片预览专用缩放视图：
 * - 双指捏合缩放（1.0x ~ 3.5x）与双击 1.0x / 1.5x 平滑切换；
 * - 放大后支持边界约束拖拽，到达左右边界自动放行给 ViewPager2 翻页；
 * - 1.0x 状态下支持下滑手势实时联动背景渐隐与缩放关闭。
 */
class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AppCompatImageView(context, attrs, defStyleAttr) {

    /** 单击回调（通常用于显隐顶/底工具栏）。 */
    var onSingleTap: (() -> Unit)? = null

    /** 缩放倍率变更回调（范围 `[MIN_SCALE, MAX_SCALE]`）。 */
    var onScaleChanged: ((Float) -> Unit)? = null

    /** 1.0x 态下拉关闭过程中的实时位移与归一化进度回调。 */
    var onPullDismissUpdate: ((translationY: Float, progress: Float) -> Unit)? = null

    /** 1.0x 态下拉关闭手势结束回调，参数为是否达到关闭阈值。 */
    var onPullDismissEnd: ((shouldDismiss: Boolean) -> Unit)? = null

    /** 居中自适应基准矩阵（fit-center）。 */
    private val baseMatrix = Matrix()

    /** 用户手势附加的缩放与平移增量矩阵。 */
    private val supplementMatrix = Matrix()

    /** 合成后的最终绘制矩阵（`baseMatrix` 后乘 `supplementMatrix`）。 */
    private val drawMatrix = Matrix()
    private val matrixValues = FloatArray(9)
    private val displayRect = RectF()

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val motion by lazy { UiMotion(context) }
    private var insetTop = 0f
    private var insetBottom = 0f
    private val fitHeight get() = (height - paddingTop - paddingBottom - insetTop - insetBottom).coerceAtLeast(1f)
    private var downScreenY = 0f
    private var downScreenX = 0f
    private var multiTouch = false
    private var zoomAnimator: ValueAnimator? = null

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var isDragging = false
    private var isPullDismissing = false

    /** 当前相对基准适配尺寸的缩放倍率。 */
    val currentScale: Float
        get() {
            supplementMatrix.getValues(matrixValues)
            return matrixValues[Matrix.MSCALE_X]
        }

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                cancelZoomAnimation()
                cancelPull()
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                if (factor.isNaN() || factor.isInfinite() || factor == 1f) return false
                val current = currentScale
                val target = (current * factor).coerceIn(MIN_SCALE, MAX_SCALE)
                val appliedFactor = target / current
                supplementMatrix.postScale(appliedFactor, appliedFactor, detector.focusX, detector.focusY - insetTop)
                applyMatrix()
                onScaleChanged?.invoke(currentScale)
                return true
            }
        },
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(event: MotionEvent): Boolean {
                performClick()
                return true
            }

            override fun onDoubleTap(event: MotionEvent): Boolean {
                val target = if (currentScale > DOUBLE_TAP_THRESHOLD) MIN_SCALE else DEFAULT_ZOOM_SCALE
                animateZoomTo(target, event.x, event.y)
                return true
            }
        },
    )

    init {
        scaleType = ScaleType.MATRIX
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        resetZoom(notify = true)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width > 0 && height > 0) {
            updateBaseMatrix()
            applyMatrix()
        }
    }

    /** 只改变图片适配矩阵，工具栏过渡中无需反复测量整个 ViewPager。 */
    internal fun fitBetweenBars(top: Float, bottom: Float) {
        if (insetTop == top && insetBottom == bottom) return
        insetTop = top
        insetBottom = bottom
        updateBaseMatrix()
        applyMatrix()
    }

    /** 重置缩放和平移至 1.0x 居中基准态。 */
    fun resetZoom(notify: Boolean = false) {
        cancelZoomAnimation()
        supplementMatrix.reset()
        updateBaseMatrix()
        applyMatrix()
        if (notify) {
            onScaleChanged?.invoke(MIN_SCALE)
        }
    }

    /** 以指定焦点平滑缩放到 [targetScale]。 */
    fun animateZoomTo(targetScale: Float, focusX: Float = width / 2f, focusY: Float = height / 2f) {
        val clampedScale = targetScale.coerceIn(MIN_SCALE, MAX_SCALE)
        val startScale = currentScale
        cancelZoomAnimation()
        fun applyScale(scale: Float) {
            if (scale == MIN_SCALE) {
                supplementMatrix.reset()
            } else {
                val factor = scale / currentScale
                supplementMatrix.postScale(factor, factor, focusX, focusY - insetTop)
            }
            applyMatrix()
            onScaleChanged?.invoke(currentScale)
        }
        if (!motion.enabled || abs(clampedScale - startScale) < 0.01f) {
            applyScale(clampedScale)
            return
        }
        zoomAnimator = ValueAnimator.ofFloat(startScale, clampedScale).apply {
            duration = motion.medium
            interpolator = motion.standard
            addUpdateListener { applyScale(it.animatedValue as Float) }
            start()
        }
    }

    private fun cancelPull() {
        if (!isPullDismissing) return
        isPullDismissing = false
        onPullDismissEnd?.invoke(false)
    }

    override fun performClick(): Boolean {
        super.performClick()
        onSingleTap?.invoke()
        return true
    }

    // 单击已通过 gestureDetector.onSingleTapConfirmed 转发至 performClick()
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (drawable == null) return super.onTouchEvent(event)

        if (event.actionMasked == MotionEvent.ACTION_DOWN) cancelZoomAnimation()
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                lastTouchX = event.x
                lastTouchY = event.y
                multiTouch = false
                downScreenX = event.rawX
                downScreenY = event.rawY
                downTouchX = event.x
                downTouchY = event.y
                isDragging = false
                isPullDismissing = false
                if (currentScale > ZOOM_EPSILON) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouch = true
                cancelPull()
                parent?.requestDisallowInterceptTouchEvent(true)
            }

            MotionEvent.ACTION_MOVE -> {
                if (scaleDetector.isInProgress) return true
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex < 0) return true
                val touchX = event.getX(pointerIndex)
                val touchY = event.getY(pointerIndex)
                val deltaX = touchX - lastTouchX
                val deltaY = touchY - lastTouchY

                if (currentScale > ZOOM_EPSILON) {
                    if (!isDragging && (abs(touchX - downTouchX) > touchSlop || abs(touchY - downTouchY) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val canPanHorizontally = canPanHorizontal(deltaX)
                        // 已抵左右边界且横向滑动占主导时放行给 ViewPager2 翻页
                        if (!canPanHorizontally && abs(deltaX) > abs(deltaY) * 1.4f) {
                            parent?.requestDisallowInterceptTouchEvent(false)
                        } else {
                            parent?.requestDisallowInterceptTouchEvent(true)
                            supplementMatrix.postTranslate(deltaX, deltaY)
                            applyMatrix()
                        }
                    }
                } else {
                    if (multiTouch) return true
                    // 父层会随手势平移和缩放，局部坐标会把上一帧位移反馈给下一帧。
                    val totalDeltaX = event.rawX - downScreenX
                    val totalDeltaY = event.rawY - downScreenY
                    // 1.0x 态下纵向主导下滑触发下拉关闭，阻断横向翻页
                    if (!isPullDismissing && totalDeltaY > touchSlop && totalDeltaY > abs(totalDeltaX) * 1.3f) {
                        isPullDismissing = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (isPullDismissing) {
                        val dragY = max(0f, totalDeltaY)
                        val progress = (dragY / max(fitHeight * 0.35f, 1f)).coerceIn(0f, 1f)
                        onPullDismissUpdate?.invoke(dragY, progress)
                    }
                }
                lastTouchX = touchX
                lastTouchY = touchY
            }

            MotionEvent.ACTION_POINTER_UP -> {
                // 主触控指抬起时无缝切换至另一指，防止平移基准突跳
                val pointerIndex = event.actionIndex
                val pointerId = event.getPointerId(pointerIndex)
                if (pointerId == activePointerId) {
                    val newIndex = if (pointerIndex == 0) 1 else 0
                    if (newIndex < event.pointerCount) {
                        activePointerId = event.getPointerId(newIndex)
                        lastTouchX = event.getX(newIndex)
                        lastTouchY = event.getY(newIndex)
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isPullDismissing) {
                    val totalDeltaY = event.rawY - downScreenY
                    val shouldDismiss = event.actionMasked == MotionEvent.ACTION_UP &&
                        totalDeltaY > max(fitHeight * 0.16f, DISMISS_MIN_DP * resources.displayMetrics.density)
                    isPullDismissing = false
                    onPullDismissEnd?.invoke(shouldDismiss)
                }
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isDragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    /** 判断图片在水平方向 [deltaX] 上是否仍有可平移余量。 */
    private fun canPanHorizontal(deltaX: Float): Boolean {
        val rect = computeDisplayRect() ?: return false
        val viewWidth = (width - paddingLeft - paddingRight).toFloat()
        if (rect.width() <= viewWidth + 1f) return false
        return if (deltaX > 0f) {
            rect.left < -1f
        } else {
            rect.right > viewWidth + 1f
        }
    }

    /** 计算使图片完整居中显示的 fit-center 基准矩阵。 */
    private fun updateBaseMatrix() {
        val currentDrawable = drawable ?: return
        val viewWidth = (width - paddingLeft - paddingRight).toFloat()
        val viewHeight = fitHeight
        val drawableWidth = currentDrawable.intrinsicWidth.toFloat()
        val drawableHeight = currentDrawable.intrinsicHeight.toFloat()
        if (viewWidth <= 0f || viewHeight <= 0f || drawableWidth <= 0f || drawableHeight <= 0f) return

        baseMatrix.reset()
        val scale = min(viewWidth / drawableWidth, viewHeight / drawableHeight)
        val offsetX = (viewWidth - drawableWidth * scale) * 0.5f
        val offsetY = (viewHeight - drawableHeight * scale) * 0.5f
        baseMatrix.postScale(scale, scale)
        baseMatrix.postTranslate(offsetX, offsetY)
    }

    /** 合成基准矩阵与手势矩阵，边界钳制后重新合成并应用到视图。 */
    private fun applyMatrix() {
        drawMatrix.set(baseMatrix)
        drawMatrix.postConcat(supplementMatrix)
        clampTranslation()
        drawMatrix.set(baseMatrix)
        drawMatrix.postConcat(supplementMatrix)
        drawMatrix.postTranslate(0f, insetTop)
        imageMatrix = drawMatrix
    }

    /** 将图片显示区域约束在视口边界内：小于视口时居中，大于视口时不留黑边。 */
    private fun clampTranslation() {
        val rect = computeDisplayRect() ?: return
        val viewWidth = (width - paddingLeft - paddingRight).toFloat()
        val viewHeight = fitHeight
        if (viewWidth <= 0f || viewHeight <= 0f) return

        val deltaX = when {
            rect.width() <= viewWidth -> (viewWidth - rect.width()) * 0.5f - rect.left
            rect.left > 0f -> -rect.left
            rect.right < viewWidth -> viewWidth - rect.right
            else -> 0f
        }
        val deltaY = when {
            rect.height() <= viewHeight -> (viewHeight - rect.height()) * 0.5f - rect.top
            rect.top > 0f -> -rect.top
            rect.bottom < viewHeight -> viewHeight - rect.bottom
            else -> 0f
        }
        if (deltaX != 0f || deltaY != 0f) {
            supplementMatrix.postTranslate(deltaX, deltaY)
        }
    }

    private fun computeDisplayRect(): RectF? {
        val currentDrawable = drawable ?: return null
        displayRect.set(
            0f,
            0f,
            currentDrawable.intrinsicWidth.toFloat(),
            currentDrawable.intrinsicHeight.toFloat(),
        )
        drawMatrix.mapRect(displayRect)
        return displayRect
    }

    private fun cancelZoomAnimation() {
        zoomAnimator?.cancel()
        zoomAnimator = null
    }

    override fun onDetachedFromWindow() {
        cancelZoomAnimation()
        super.onDetachedFromWindow()
    }

    companion object {
        const val MIN_SCALE = 1.0f
        const val DEFAULT_ZOOM_SCALE = 1.5f
        const val MAX_SCALE = 3.5f

        /** 判定是否已处于放大态的浮点容差。 */
        private const val ZOOM_EPSILON = 1.02f

        /** 双击时还原 1.0x 与放大至 1.5x 的分界倍率。 */
        private const val DOUBLE_TAP_THRESHOLD = 1.15f

        /** 下拉关闭触发的最小绝对位移（dp）。 */
        private const val DISMISS_MIN_DP = 96f
    }
}
