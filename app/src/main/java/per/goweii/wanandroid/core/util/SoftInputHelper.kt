package per.goweii.wanandroid.core.util

import android.animation.ObjectAnimator
import android.app.Activity
import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator

/**
 * 监听软键盘的打开和隐藏（原 `SoftInputHelper.java` 的 Kotlin 化）：
 * 打开时滚动/平移布局，可设置仅在某几个 EditText 获取焦点时开启。
 */
class SoftInputHelper private constructor(activity: Activity) :
    ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnGlobalFocusChangeListener {

    private val window: Window = activity.window
    private val rootView: View = window.decorView.rootView

    private var duration = 300L
    private var moveView: View? = null
    private val focusBottomMap: MutableMap<View, View> = HashMap(1)
    private var onSoftInputListener: OnSoftInputListener? = null

    private var useScroll = false

    private var isOpened = false
    private var moveHeight = 0
    private var isFocusChange = false

    private val moveRunnable = Runnable { calcToMove() }

    init {
        val observer = rootView.viewTreeObserver
        observer.addOnGlobalLayoutListener(this)
        observer.addOnGlobalFocusChangeListener(this)
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }

    fun detach() {
        if (rootView.viewTreeObserver.isAlive) {
            rootView.viewTreeObserver.removeOnGlobalLayoutListener(this)
            rootView.viewTreeObserver.removeOnGlobalFocusChangeListener(this)
        }
    }

    fun moveBy(moveView: View): SoftInputHelper {
        this.moveView = moveView
        return this
    }

    fun moveWith(bottomView: View, vararg focusViews: View): SoftInputHelper {
        for (focusView in focusViews) {
            focusBottomMap[focusView] = bottomView
        }
        return this
    }

    fun listener(onSoftInputListener: OnSoftInputListener): SoftInputHelper {
        this.onSoftInputListener = onSoftInputListener
        return this
    }

    fun duration(duration: Long): SoftInputHelper {
        this.duration = duration
        return this
    }

    /** 设置 moveView 以 ScrollY 属性滚动内容。 */
    fun moveWithScroll(): SoftInputHelper {
        useScroll = true
        return this
    }

    /** 设置 moveView 以 TranslationY 属性移动位置。 */
    fun moveWithTranslation(): SoftInputHelper {
        useScroll = false
        return this
    }

    override fun onGlobalLayout() {
        val isOpen = isSoftOpen()
        if (isOpen) {
            if (!isOpened) {
                isOpened = true
                onSoftInputListener?.onOpen()
            }
            if (moveView != null) {
                if (isFocusChange) {
                    isFocusChange = false
                    rootView.removeCallbacks(moveRunnable)
                }
                calcToMove()
            }
        } else {
            if (isOpened) {
                isOpened = false
                onSoftInputListener?.onClose()
            }
            if (moveView != null) {
                moveHeight = 0
                move()
            }
        }
    }

    private fun calcToMove() {
        val focusView = isViewFocus()
        if (focusView != null) {
            val bottomView = focusBottomMap[focusView]
            if (bottomView != null) {
                val rect = getRootViewRect()
                val bottomViewY = getBottomViewY(bottomView)
                if (bottomViewY > rect.bottom) {
                    moveHeight += bottomViewY - rect.bottom
                    move()
                } else if (bottomViewY < rect.bottom) {
                    val offHeight = -(bottomViewY - rect.bottom)
                    if (moveHeight > 0) {
                        moveHeight = if (moveHeight >= offHeight) moveHeight - offHeight else 0
                        move()
                    }
                }
            }
        } else {
            moveHeight = 0
            move()
        }
    }

    override fun onGlobalFocusChanged(oldFocus: View?, newFocus: View?) {
        if (isOpened && moveView != null) {
            isFocusChange = true
            rootView.postDelayed(moveRunnable, 100)
        }
    }

    private fun getBottomViewY(bottomView: View): Int {
        val bottomLocation = IntArray(2)
        bottomView.getLocationOnScreen(bottomLocation)
        return bottomLocation[1] + bottomView.height
    }

    private fun getRootViewRect(): Rect {
        val rect = Rect()
        rootView.getWindowVisibleDisplayFrame(rect)
        return rect
    }

    private fun move() {
        if (useScroll) scrollTo(moveHeight) else translationTo(-moveHeight)
    }

    private fun translationTo(to: Int) {
        val mv = moveView ?: return
        val translationY = mv.translationY
        if (translationY == to.toFloat()) return
        ObjectAnimator.ofFloat(mv, "translationY", translationY, to.toFloat()).apply {
            interpolator = DecelerateInterpolator()
            duration = this@SoftInputHelper.duration
            start()
        }
    }

    private fun scrollTo(to: Int) {
        val mv = moveView ?: return
        val scrollY = mv.scrollY
        if (scrollY == to) return
        ObjectAnimator.ofInt(mv, "scrollY", scrollY, to).apply {
            interpolator = DecelerateInterpolator()
            duration = this@SoftInputHelper.duration
            start()
        }
    }

    /** 以用户可用高度变化值大于 1/4 总高度作为软键盘打开判断依据。 */
    private fun isSoftOpen(): Boolean {
        val rect = getRootViewRect()
        val usableHeightNow = rect.bottom - rect.top
        val usableHeightSansKeyboard = rootView.height
        val heightDifference = usableHeightSansKeyboard - usableHeightNow
        return heightDifference > usableHeightSansKeyboard / 4
    }

    private fun isViewFocus(): View? {
        val focusView = window.currentFocus
        for (view in focusBottomMap.keys) {
            if (focusView == view) return view
        }
        return null
    }

    interface OnSoftInputListener {
        /** 软键盘由关闭变为打开时调用。 */
        fun onOpen()

        /** 软键盘由打开变为关闭时调用。 */
        fun onClose()
    }

    companion object {
        @JvmStatic
        fun attach(activity: Activity): SoftInputHelper = SoftInputHelper(activity)
    }
}
