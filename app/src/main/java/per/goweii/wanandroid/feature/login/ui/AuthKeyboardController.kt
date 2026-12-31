package per.goweii.wanandroid.feature.login.ui

import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import per.goweii.wanandroid.core.ext.requestApplyInsetsWhenAttached
import per.goweii.wanandroid.databinding.ActivityAuthBinding
import kotlin.math.roundToInt

/** IME、焦点与表单伸缩共用真实滚动位置，避免临时平移和滚动交接时闪回。 */
internal class AuthKeyboardController(private val binding: ActivityAuthBinding) {
    private val scroll = binding.nsvAuth
    private val container = binding.llMainContainer
    private val baseLeft = container.paddingLeft
    private val baseRight = container.paddingRight
    private val baseBottom = container.paddingBottom
    private val baseScrollPadding = scroll.paddingBottom
    private val margin = (16f * scroll.resources.displayMetrics.density).roundToInt()
    private val imeType = WindowInsetsCompat.Type.ime()
    private val rect = Rect()
    private var animation: WindowInsetsAnimationCompat? = null
    private var startScroll = 0
    private var startPadding = 0
    private var fraction = 0f
    private var keyboardHeight = 0
    private var sessionHeight = 0
    private var pending = false
    private val viewportChanged =
        View.OnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) onFormChanged()
        }
    
    // 无动画切换到安全键盘时，系统可能先分发一次高度为 0 的 Insets。
    // 只延迟确认这种无动画的消失，正常收起由系统动画直接驱动。
    private val confirmHidden = Runnable {
        if (animation != null) return@Runnable
        val bottom = ViewCompat.getRootWindowInsets(scroll)?.getInsets(imeType)?.bottom ?: 0
        if (bottom > 0) {
            ViewCompat.requestApplyInsets(binding.rootAuth)
        } else {
            updateHeight(0)
            scroll.invalidate()
        }
    }
    private val beforeDraw = ViewTreeObserver.OnPreDrawListener {
        if (pending) {
            pending = false
            positionForm()
        }
        true
    }
    
    fun attach() {
        scroll.addOnLayoutChangeListener(viewportChanged)
        scroll.viewTreeObserver.addOnPreDrawListener(beforeDraw)
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootAuth) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val imeBottom = insets.getInsets(imeType).bottom
            container.updatePadding(
                left = baseLeft + bars.left,
                right = baseRight + bars.right,
                bottom = baseBottom + bars.bottom,
            )
            scroll.removeCallbacks(confirmHidden)
            if (imeBottom == 0 && keyboardHeight > 0 && animation == null && scroll.hasFocus()) {
                scroll.postDelayed(confirmHidden, 150L)
            } else {
                updateHeight((imeBottom - bars.bottom).coerceAtLeast(0))
            }
            insets
        }
        ViewCompat.setWindowInsetsAnimationCallback(binding.rootAuth, callback)
        binding.rootAuth.requestApplyInsetsWhenAttached()
    }
    
    fun dispose() {
        scroll.removeOnLayoutChangeListener(viewportChanged)
        scroll.removeCallbacks(confirmHidden)
        scroll.viewTreeObserver.removeOnPreDrawListener(beforeDraw)
        ViewCompat.setWindowInsetsAnimationCallback(binding.rootAuth, null)
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootAuth, null)
    }
    
    fun onFormChanged() {
        if (keyboardHeight > 0 || animation != null) pending = true
    }
    
    private fun updateHeight(height: Int) {
        if (keyboardHeight > 0 || height > 0) pending = true
        keyboardHeight = height
        // 同一次输入期间，普通键盘、密码键盘和候选栏可能反复改变高度。
        sessionHeight = if (height == 0 && animation == null) 0 else maxOf(sessionHeight, height)
        applyScrollRange()
    }
    
    private fun applyScrollRange() {
        // clipToPadding=false，提前预留滚动空间但不裁掉正在露出的内容。
        // 收起时保留起始范围，直到键盘落下再释放，防止系统提前把 scrollY 钳到 0。
        val endPadding = baseScrollPadding + keyboardHeight
        val padding = if (animation == null) endPadding else maxOf(startPadding, endPadding)
        if (scroll.paddingBottom != padding) scroll.updatePadding(bottom = padding)
    }
    
    private fun positionForm() {
        if (scroll.height == 0) return
        val target = if (keyboardHeight == 0) 0 else targetScroll()
        val y =
            if (animation == null) target else (startScroll + (target - startScroll) * fraction).roundToInt()
        if (scroll.scrollY != y) scroll.scrollTo(0, y)
    }
    
    private fun targetScroll(): Int {
        val viewport = scroll.height - baseScrollPadding - sessionHeight
        bounds(binding.btnSubmit)
        val required = (rect.bottom + margin - viewport).coerceAtLeast(0)
        // 注册时把 Logo 停靠到顶栏，给输入法切换留出余量。展开进度与确认框一致。
        val dock =
            binding.vLogoSpacer.top + binding.vLogoSpacer.height / 2f + binding.flTopBarInner.height / 2f
        val wanted = maxOf(required, (dock * binding.revealConfirm.progress).roundToInt())
        val focused = when {
            binding.etAccount.hasFocus() -> binding.tilAccount
            binding.etPassword.hasFocus() -> binding.tilPassword
            binding.etConfirmPassword.hasFocus() -> binding.tilConfirmPassword
            else -> return wanted
        }
        bounds(focused)
        return wanted.coerceAtMost((rect.top - margin).coerceAtLeast(0))
    }
    
    private fun bounds(view: View) {
        view.getDrawingRect(rect)
        binding.llAuthContent.offsetDescendantRectToMyCoords(view, rect)
    }
    
    private val callback =
        object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            override fun onPrepare(animation: WindowInsetsAnimationCompat) {
                if (animation.typeMask and imeType == 0) return
                scroll.removeCallbacks(confirmHidden)
                this@AuthKeyboardController.animation = animation
                startScroll = scroll.scrollY
                startPadding = scroll.paddingBottom
                fraction = 0f
            }
            
            override fun onProgress(
                insets: WindowInsetsCompat,
                runningAnimations: MutableList<WindowInsetsAnimationCompat>,
            ): WindowInsetsCompat {
                val active = animation ?: return insets
                if (active in runningAnimations) {
                    fraction = active.interpolatedFraction.coerceIn(0f, 1f)
                    positionForm()
                }
                return insets
            }
            
            override fun onEnd(animation: WindowInsetsAnimationCompat) {
                if (animation !== this@AuthKeyboardController.animation) return
                this@AuthKeyboardController.animation = null
                if (keyboardHeight == 0) sessionHeight = 0
                applyScrollRange()
                pending = true
                scroll.invalidate()
            }
        }
}
