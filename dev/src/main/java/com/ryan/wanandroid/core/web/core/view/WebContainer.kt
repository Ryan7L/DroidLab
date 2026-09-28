package com.ryan.wanandroid.core.web.core.view

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.view.ScrollingView
import com.donkingliang.consecutivescroller.IConsecutiveScroller
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.utils.ResUtils
import per.goweii.heartview.HeartView
import java.lang.reflect.Method
import kotlin.math.hypot
import kotlin.random.Random

/**
 * WebView 容器,承载 WebView 并提供两个附加能力:
 *
 * 1. **双击点赞动画**:识别双击手势,在点击位置播放心形飘动动画(类似短视频双击点赞效果),
 *    同时区分"单次双击"(onDoubleClick)和"双击后持续按住滑动"(onDoubleClicking,
 *    连续触发多个心形动画,常见于连击点赞交互)。
 * 2. **[IConsecutiveScroller] 接口实现**:配合 ConsecutiveScroller 库,让内部 WebView
 *    的滚动状态(是否可滚动、滚动范围/偏移/可视区域)能被外部连续滚动容器正确识别,
 *    从而实现"多个可滚动 View 在同一个页面里衔接滚动"的效果。
 * 注: 使用IConsecutiveScroller主要是因为 在WebView底部还有广告视图，IConsecutiveScroller是让webView和底部的广告视图 能够平滑的衔接滚动，需要自定义的WebView继承ScrollView
 *
 */
class WebContainer @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr), IConsecutiveScroller {
    
    /** 系统定义的"认为是滑动而非点击"的最小位移阈值(dp 转换后的 px) */
    private val touchSlop: Float = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    
    /** 系统定义的"按下到抬起在此时间内视为点击"的超时阈值 */
    private val tapTimeout: Long = ViewConfiguration.getTapTimeout().toLong()
    
    /** 系统定义的"两次点击间隔在此时间内视为双击"的超时阈值 */
    private val doubleTapTimeout: Long = ViewConfiguration.getDoubleTapTimeout().toLong()
    
    private var downTime = 0L
    private var downX = 0f
    private var downY = 0f
    private var lastDownX = 0f
    private var lastDownY = 0f
    private var lastTouchTime = 0L
    
    private var onDoubleClickListener: OnDoubleClickListener? = null
    private var onTouchDownListener: OnTouchDownListener? = null
    
    /** 当前正在播放的心形动画集合,用于 View 销毁时统一取消,避免动画持有已 detach 的 View 造成泄漏 */
    private val heartAnimators = mutableListOf<Animator>()
    
    /**
     * 标记"当前这一轮双击是否已经触发过 onDoubleClick"。
     * 双击后如果手指不抬起继续小幅度滑动(比如连续点赞场景),
     * 靠这个标记区分"刚识别到双击的那一下"和"双击后的持续触摸"。
     */
    private var doubleClicked = false
    
    /** 双击状态重置任务:一段时间没有新的点击后,自动把 [doubleClicked] 复位,避免影响下一次独立的双击判断 */
    private val doubleClickTimeoutRunnable = Runnable { doubleClicked = false }
    
    /**
     * 反射方法缓存:Key 为方法名,Value 为已开启 setAccessible 的 [Method] 对象。
     *
     * 原生 [WebView] 的 computeHorizontalScrollRange 等方法在 [View] 基类中是 protected,
     * 无法直接调用,只能通过反射访问。缓存 Method 对象是为了避免每次滚动回调都重新走一遍
     * `getDeclaredMethod` 的反射查找开销(该操作本身较重,滚动回调又是高频调用场景)。
     */
    private val methodCache = mutableMapOf<String, Method>()
    
    private val random = Random(System.currentTimeMillis())
    
    init {
        setBackgroundColor(0)
    }
    
    fun setOnDoubleClickListener(listener: OnDoubleClickListener?) {
        onDoubleClickListener = listener
    }
    
    fun setOnTouchDownListener(listener: OnTouchDownListener?) {
        onTouchDownListener = listener
    }
    
    /**
     * 初始化按下坐标为容器中心点,避免容器尚未收到任何触摸事件、
     * 但业务方却提前调用了依赖 downX/downY 的逻辑时坐标为 (0,0) 的边界情况。
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        downX = width / 2F
        downY = height / 2F
    }
    
    /**
     * 拦截触摸事件,识别"点击"与"双击"手势。
     *
     * 判定规则:
     * - **点击(click)**:按下到抬起的位移小于 [touchSlop],且耗时小于 [tapTimeout]。
     * - **双击(double click)**:两次点击的间隔小于 [doubleTapTimeout],
     *   且两次按下点的位移小于 `touchSlop * 5`(比普通点击的位移容差更宽松,
     *   因为双击时手指不一定精确点在同一位置)。
     * - **双击后持续触摸(double clicking)**:已经识别出双击、且本次抬起仍在 [touchSlop] 范围内
     *   (即没有发生明显滑动),视为双击状态的延续,用于触发连续点赞动画。
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downTime = System.currentTimeMillis()
                onTouchDownListener?.onTouchDown()
            }
            
            MotionEvent.ACTION_UP -> {
                val upX = event.x
                val upY = event.y
                val currTime = System.currentTimeMillis()
                val inTouchSlop = getDistance(downX, downY, upX, upY) < touchSlop
                val inTapTimeout = currTime - downTime < tapTimeout
                val isClick = inTouchSlop && inTapTimeout
                
                if (isClick) {
                    if (currTime - lastTouchTime < doubleTapTimeout && getDistance(
                            downX,
                            downY,
                            lastDownX,
                            lastDownY
                        ) < touchSlop * 5
                    ) {
                        if (!doubleClicked) {
                            doubleClicked = true
                            onDoubleClickListener?.onDoubleClick(upX, upY)
                        }
                    }
                    lastDownX = downX
                    lastDownY = downY
                    lastTouchTime = currTime
                }
                
                if (doubleClicked && inTouchSlop) {
                    showHeartAnim(upX, upY)
                }
                
                removeCallbacks(doubleClickTimeoutRunnable)
                postDelayed(doubleClickTimeoutRunnable, doubleTapTimeout * 3)
            }
        }
        return super.dispatchTouchEvent(event)
    }
    
    /**
     * View 从窗口移除时,取消所有正在播放的心形动画。
     *
     * 必须做这一步:[AnimatorSet] 持有 [heartAnimators] 里心形 View 的引用,
     * 如果 WebContainer 已经 detach(比如页面被销毁),动画还在跑,
     * 动画结束回调里的 `removeView` 等操作会对一个已经无意义的 View 树进行操作,
     * 属于典型的内存泄漏/无效操作来源。
     */
    override fun onDetachedFromWindow() {
        heartAnimators.forEach { it.cancel() }
        heartAnimators.clear()
        super.onDetachedFromWindow()
    }
    
    /** 计算两点间欧氏距离,用于触摸位移判断 */
    private fun getDistance(x1: Float, y1: Float, x2: Float, y2: Float): Double {
        return hypot((x2 - x1).toDouble(), (y2 - y1).toDouble())
    }
    
    /**
     * 在指定坐标播放一次心形点赞动画。
     *
     * 心形 View 创建后先设为 INVISIBLE,等 `post` 到下一帧布局完成、
     * 拿到实际宽高后再设置精确的锚点位置和动画,避免用 0 尺寸计算出错误的坐标。
     *
     * @param x 触摸点在容器坐标系下的 X 坐标(心形中心会对齐到该点)
     * @param y 触摸点在容器坐标系下的 Y 坐标(心形底部会对齐到该点,即动画从触摸点向上飘)
     */
    private fun showHeartAnim(x: Float, y: Float) {
        val heartView = createHeartView()
        heartView.visibility = View.INVISIBLE
        heartView.post {
            heartView.pivotX = heartView.width / 2F
            heartView.pivotY = heartView.height.toFloat()
            heartView.x = x - heartView.width / 2F
            heartView.y = y - heartView.height
            val animator = createHeartAnim(heartView)
            heartAnimators.add(animator)
            animator.start()
        }
        addView(heartView)
    }
    
    /**
     * 构建心形动画:先"入场"(淡入 + 回弹放大),停留片刻后"出场"(淡出 + 继续放大 + 向上飘出)。
     *
     * 入场/出场分为两个 [AnimatorSet] 用 `playSequentially` 串联,
     * 内部又各自用 `playTogether` 让透明度、缩放、位移同时进行,层次分明。
     *
     * 心形会有 30% 概率左倾 15°、30% 概率右倾 -15°、其余居中,增加动画随机性,
     * 避免连续点赞时所有心形完全一致显得呆板。
     */
    fun createHeartAnim(heartView: View): Animator {
        val randomValue = random.nextFloat()
        val rotation = when {
            randomValue < 0.3F -> 15F
            randomValue > 0.7F -> -15F
            else -> 0F
        }
        heartView.rotation = rotation
        
        val alphaIn = ObjectAnimator.ofFloat(heartView, "alpha", 0F, 1F).apply {
            interpolator = DecelerateInterpolator()
        }
        val scaleXIn = ObjectAnimator.ofFloat(heartView, "scaleX", 0.3F, 1F).apply {
            interpolator = OvershootInterpolator()
        }
        val scaleYIn = ObjectAnimator.ofFloat(heartView, "scaleY", 0.3F, 1F).apply {
            interpolator = OvershootInterpolator()
        }
        val setIn = AnimatorSet().apply {
            playTogether(alphaIn, scaleXIn, scaleYIn)
            duration = 300
        }
        
        val alphaOut = ObjectAnimator.ofFloat(heartView, "alpha", 1F, 0F).apply {
            interpolator = AccelerateInterpolator()
        }
        val scaleXOut = ObjectAnimator.ofFloat(heartView, "scaleX", 1F, 1.5F).apply {
            interpolator = AccelerateInterpolator()
        }
        val scaleYOut = ObjectAnimator.ofFloat(heartView, "scaleY", 1F, 1.5F).apply {
            interpolator = AccelerateInterpolator()
        }
        val transYOut = ObjectAnimator.ofFloat(
            heartView,
            "translationY",
            heartView.translationY,
            heartView.translationY - heartView.height * 1.5F
        ).apply {
            interpolator = AccelerateInterpolator()
        }
        val setOut = AnimatorSet().apply {
            playTogether(alphaOut, scaleXOut, scaleYOut, transYOut)
            duration = 500
            startDelay = 200
        }
        
        return AnimatorSet().apply {
            playSequentially(setIn, setOut)
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationStart(animation: Animator) {
                    heartView.visibility = View.VISIBLE
                }
                
                override fun onAnimationEnd(animation: Animator) {
                    removeView(heartView)
                }
                
                override fun onAnimationCancel(animation: Animator) = Unit
                override fun onAnimationRepeat(animation: Animator) = Unit
            })
        }
    }
    
    /** 创建一个心形 View 实例,尺寸取容器宽度的 27%,颜色跟随主题属性 */
    private fun createHeartView(): View {
        val size =
            (width * 0.27F).toInt()  // 先在外层(WebContainer 的方法体内)算好尺寸,此时 width 明确是 WebContainer.width
        val themeContext = context
        return HeartView(themeContext).apply {
            setCenter(-0.5f, -0.5f)
            setRadiusPercent(0.6F)
            setColor(ContextCompat.getColor(themeContext, R.color.heart_center))
            setEdgeColor(ContextCompat.getColor(themeContext, R.color.heart_outer))
            setStrokeWidthDp(0f)
            layoutParams = LayoutParams(size, size)  // 直接用外部算好的 size,不在 apply 作用域内访问 width
        }
    }
    
    // ============================== IConsecutiveScroller 实现 ==============================
    //
    // 以下 compute* 系列方法统一遵循相同的分派逻辑:
    // 1. 找到容器内当前的 WebView 子 View;
    // 2. 若该 View 实现了 ScrollingView 接口(如我们自定义的 PoolableWebView),
    //    直接调用其公开的 compute* 方法;
    // 3. 否则(普通原生 WebView 未实现 ScrollingView,该方法在 View 基类中是 protected),
    //    退化为反射调用;
    // 4. 找不到 WebView 子 View 时,回退到 FrameLayout 默认实现。
    //
    // 为避免 6 个方法重复同样的判断结构,抽出 [computeScroll] 统一处理。
    
    override fun computeHorizontalScrollRange(): Int =
        computeScroll(ScrollingView::computeHorizontalScrollRange, "computeHorizontalScrollRange") {
            super.computeHorizontalScrollRange()
        }
    
    override fun computeHorizontalScrollOffset(): Int = computeScroll(
        ScrollingView::computeHorizontalScrollOffset,
        "computeHorizontalScrollOffset"
    ) {
        super.computeHorizontalScrollOffset()
    }
    
    override fun computeHorizontalScrollExtent(): Int = computeScroll(
        ScrollingView::computeHorizontalScrollExtent,
        "computeHorizontalScrollExtent"
    ) {
        super.computeHorizontalScrollExtent()
    }
    
    override fun computeVerticalScrollRange(): Int =
        computeScroll(ScrollingView::computeVerticalScrollRange, "computeVerticalScrollRange") {
            super.computeVerticalScrollRange()
        }
    
    override fun computeVerticalScrollOffset(): Int =
        computeScroll(ScrollingView::computeVerticalScrollOffset, "computeVerticalScrollOffset") {
            super.computeVerticalScrollOffset()
        }
    
    override fun computeVerticalScrollExtent(): Int =
        computeScroll(ScrollingView::computeVerticalScrollExtent, "computeVerticalScrollExtent") {
            super.computeVerticalScrollExtent()
        }
    
    /**
     * compute* 系列方法的统一分派逻辑,避免 6 个 override 各写一遍相同的判断结构。
     *
     * @param scrollingViewCall 当子 View 是 [ScrollingView] 时调用的对应方法引用
     * @param reflectMethodName 当子 View 不是 [ScrollingView] 时,反射调用的方法名
     * @param fallback 找不到 WebView 子 View 时的兜底实现(即 super 的默认行为)
     */
    private inline fun computeScroll(
        scrollingViewCall: (ScrollingView) -> Int, reflectMethodName: String, fallback: () -> Int
    ): Int {
        val view = getCurrentWebView() ?: return fallback()
        if (view is ScrollingView) {
            return scrollingViewCall(view)
        }
        return invokeViewMethod(view, reflectMethodName) ?: fallback()
    }
    
    override fun canScrollHorizontally(direction: Int): Boolean {
        return getCurrentWebView()?.canScrollHorizontally(direction) ?: super.canScrollHorizontally(
            direction
        )
    }
    
    override fun canScrollVertically(direction: Int): Boolean {
        return getCurrentWebView()?.canScrollVertically(direction) ?: super.canScrollVertically(
            direction
        )
    }
    
    override fun getCurrentScrollerView(): View? {
        return (0 until childCount).map { getChildAt(it) }.firstOrNull { it is WebView }
    }
    
    override fun getScrolledViews(): List<View> {
        val view = currentScrollerView ?: return emptyList()
        return listOf(view)
    }
    
    /**
     * 获取容器内当前的 WebView 子 View。
     *
     * 注:[PoolableWebView] 本身就继承自 [WebView],因此这里只需判断 `is WebView`
     * 即可覆盖所有情况,不需要(也不应该)再额外判断 `is PoolableWebView`
     * —— 原 Java 版本中 `child instanceof WebView || child instanceof PoolableWebView`
     * 的第二个分支是永远不会命中的冗余代码,已在此处移除。
     */
    fun getCurrentWebView(): View? {
        return (0 until childCount).map { getChildAt(it) }.firstOrNull { it is WebView }
    }
    
    /**
     * 反射调用 View 上的 protected compute* 方法(仅用于未实现 ScrollingView 接口的原生 WebView)。
     * 反射失败(方法不存在、调用异常等)时静默返回 null,交由调用方走兜底逻辑,不影响整体渲染流程。
     */
    private fun invokeViewMethod(view: View, methodName: String): Int? {
        return try {
            val method = methodCache.getOrPut(methodName) {
                View::class.java.getDeclaredMethod(methodName).apply { isAccessible = true }
            }
            method.invoke(view) as? Int
        } catch (e: Throwable) {
            e.printStackTrace()
            null
        }
    }
    
    fun interface OnDoubleClickListener {
        fun onDoubleClick(x: Float, y: Float)
    }
    
    fun interface OnTouchDownListener {
        fun onTouchDown()
    }
}
