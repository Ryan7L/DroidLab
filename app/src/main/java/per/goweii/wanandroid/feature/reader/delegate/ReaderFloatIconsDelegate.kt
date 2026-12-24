package per.goweii.wanandroid.feature.reader.delegate

import android.annotation.SuppressLint
import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator
import per.goweii.wanandroid.core.ext.invisible
import per.goweii.wanandroid.core.ext.visible
import per.goweii.wanandroid.databinding.ActivityArticleBinding
import per.goweii.wanandroid.feature.main.utils.FloatIconTouchListener
import per.goweii.wanandroid.ui.widget.CollectView

/**
 * 阅读页左下角浮球：展开/收起的 View 状态与动画、图标气泡提示动画。
 *
 * 只持有 Activity 的 binding 与浮球 View 引用；点击动作由 ReaderActivity 的监听器处理，
 * 不进入 ViewModel 或全局单例。动画参数与调用顺序与原实现一致。
 */
class ReaderFloatIconsDelegate(private val binding: ActivityArticleBinding) {

    data class FloatIcon(
        val container: View,
        val shadow: View,
        val icon: View,
        val tip: View,
        var tipAnim: Animator? = null,
    )

    var isVisible: Boolean = false
        private set

    private var floatIconsAnim: AnimatorSet? = null

    val icons: List<FloatIcon> by lazy {
        listOf(
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconCollect,
                binding.activityArticleFloatBtn.slCollect,
                binding.activityArticleFloatBtn.cvCollect,
                binding.activityArticleFloatBtn.tvCollectTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconReadLater,
                binding.activityArticleFloatBtn.slReadLater,
                binding.activityArticleFloatBtn.aivReadLater,
                binding.activityArticleFloatBtn.tvReadLaterTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconListen,
                binding.activityArticleFloatBtn.slListen,
                binding.activityArticleFloatBtn.aivListen,
                binding.activityArticleFloatBtn.tvListenTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconOpen,
                binding.activityArticleFloatBtn.slOpen,
                binding.activityArticleFloatBtn.aivOpen,
                binding.activityArticleFloatBtn.tvOpenTip,
            ),
            FloatIcon(
                binding.activityArticleFloatBtn.rlIconShare,
                binding.activityArticleFloatBtn.slShare,
                binding.activityArticleFloatBtn.aivShare,
                binding.activityArticleFloatBtn.tvShareTip,
            ),
        )
    }

    fun iconFor(view: View?): FloatIcon? = icons.firstOrNull { it.icon == view }

    fun showTip(floatIconOnTouched: FloatIcon?) {
        icons.forEach { floatIcon ->
            floatIcon.tipAnim?.cancel()
            if (floatIconOnTouched == floatIcon) {
                floatIcon.tipAnim = AnimatorSet().apply {
                    duration = 200L
                    interpolator = DecelerateInterpolator()
                    val fromX = if (floatIcon.tip.translationX == 0f) {
                        -floatIcon.icon.width.toFloat()
                    } else {
                        floatIcon.tip.translationX
                    }
                    val fromA = if (floatIcon.tip.alpha == 1f) 0f else floatIcon.tip.alpha
                    playTogether(
                        ObjectAnimator.ofFloat(floatIcon.tip, "translationX", fromX, 0f),
                        ObjectAnimator.ofFloat(floatIcon.tip, "alpha", fromA, 1f),
                    )
                    addListener(object : Animator.AnimatorListener {
                        override fun onAnimationStart(animation: Animator) {
                            floatIcon.tip.visible()
                        }

                        override fun onAnimationRepeat(animation: Animator) = Unit
                        override fun onAnimationEnd(animation: Animator) = Unit
                        override fun onAnimationCancel(animation: Animator) = Unit
                    })
                }
            } else {
                floatIcon.tipAnim = AnimatorSet().apply {
                    duration = 200L
                    interpolator = DecelerateInterpolator()
                    val fromX = floatIcon.tip.translationX
                    val fromA = floatIcon.tip.alpha
                    playTogether(
                        ObjectAnimator.ofFloat(
                            floatIcon.tip,
                            "translationX",
                            fromX,
                            -floatIcon.icon.width.toFloat(),
                        ),
                        ObjectAnimator.ofFloat(floatIcon.tip, "alpha", fromA, 0f),
                    )
                    addListener(object : Animator.AnimatorListener {
                        private var endByCancel = false

                        override fun onAnimationStart(animation: Animator) {
                            floatIcon.tip.visible()
                        }

                        override fun onAnimationRepeat(animation: Animator) = Unit

                        override fun onAnimationEnd(animation: Animator) {
                            if (!endByCancel && floatIcon.tip.translationX != 0f) {
                                floatIcon.tip.invisible()
                            }
                        }

                        override fun onAnimationCancel(animation: Animator) {
                            endByCancel = true
                        }
                    })
                }
            }
            floatIcon.tipAnim?.start()
        }
    }

    fun toggle() {
        isVisible = !isVisible
        if (!isVisible) {
            showTip(null)
        }
        floatIconsAnim?.cancel()
        floatIconsAnim = AnimatorSet().apply {
            val anims = mutableListOf<Animator>()
            anims.add(
                ObjectAnimator.ofFloat(
                    binding.activityArticleFloatBtn.flBack,
                    "rotation",
                    binding.activityArticleFloatBtn.flBack.rotation,
                    if (isVisible) 360f else 0f,
                ).apply {
                    duration = 300L
                    addUpdateListener {
                        if (it.animatedFraction > 0.5f) {
                            if (isVisible) {
                                binding.activityArticleFloatBtn.ivClose.visible()
                            } else {
                                binding.activityArticleFloatBtn.ivClose.invisible()
                            }
                        }
                    }
                },
            )
            icons.forEachIndexed { index, (val container, val shadow) ->
                anims.add(
                    AnimatorSet().apply {
                        duration = 300L
                        val isBegin = container.translationY == 0f
                        playTogether(
                            ObjectAnimator.ofFloat(
                                container,
                                "translationY",
                                if (isBegin) 0f else container.translationY,
                                if (isVisible) -container.height.toFloat() * (index + 1) else 0f,
                            ),
                            ObjectAnimator.ofFloat(
                                shadow,
                                "alpha",
                                if (isBegin) 0f else shadow.alpha,
                                if (isVisible) 1f else 0f,
                            ),
                        )
                    },
                )
            }
            playTogether(anims)
            interpolator = DecelerateInterpolator()
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationStart(animation: Animator) {
                    icons.forEach { it.container.visible() }
                }

                override fun onAnimationRepeat(animation: Animator) = Unit

                override fun onAnimationEnd(animation: Animator) {
                    icons.forEach {
                        if (it.container.translationY == 0f) it.container.invisible()
                    }
                }

                override fun onAnimationCancel(animation: Animator) = Unit
            })
        }
        floatIconsAnim?.start()
    }

    fun cancelAnimations() {
        floatIconsAnim?.cancel()
        icons.forEach { it.tipAnim?.cancel() }
    }

    /** 浮球与图标点击/触摸回调；具体动作由 ReaderActivity 实现。 */
    interface Callbacks {
        fun onBack()
        fun onShare()
        fun onReadLater()
        fun onOpenOriginal()
        fun onListen()
        fun isLoggedIn(): Boolean
        fun onCollectChecked(checked: Boolean)
        fun onCollectBlocked()
        fun onDoubleTapCollect()
    }

    /** 绑定浮球与图标的点击/触摸监听（原 ReaderActivity.setupFloatControls 的监听体）。 */
    @SuppressLint("ClickableViewAccessibility")
    fun bindControls(callbacks: Callbacks) {
        val touchIcons = icons.map { FloatIconTouchListener.Icon(it.icon) }
        binding.activityArticleFloatBtn.vBack.setOnTouchListener(
            FloatIconTouchListener(
                touchIcons,
                object : FloatIconTouchListener.OnFloatTouchedListener {
                    override fun onTouched(v: View?) {
                        showTip(iconFor(v))
                    }
                },
            ),
        )
        binding.activityArticleFloatBtn.vBack.setOnClickListener {
            if (isVisible) {
                toggle()
            } else {
                callbacks.onBack()
            }
        }
        binding.activityArticleFloatBtn.vBack.setOnLongClickListener {
            toggle()
            true
        }
        binding.activityArticleFloatBtn.aivShare.setOnClickListener {
            callbacks.onShare()
            if (isVisible) toggle()
        }
        binding.activityArticleFloatBtn.aivReadLater.setOnClickListener {
            callbacks.onReadLater()
            if (isVisible) toggle()
        }
        binding.activityArticleFloatBtn.aivOpen.setOnClickListener {
            callbacks.onOpenOriginal()
            if (isVisible) toggle()
        }
        binding.activityArticleFloatBtn.cvCollect.setOnClickListener(CollectView.OnClickListener { view ->
            if (!callbacks.isLoggedIn()) {
                callbacks.onCollectBlocked()
                if (isVisible) toggle()
                return@OnClickListener
            }
            callbacks.onCollectChecked(view.isChecked)
            if (isVisible) toggle()
        })
        binding.activityArticleFloatBtn.aivListen.setOnClickListener {
            callbacks.onListen()
            if (isVisible) toggle()
        }
        binding.wc.setOnTouchDownListener {
            if (isVisible) toggle()
        }
        binding.wc.setOnDoubleClickListener { _, _ ->
            if (callbacks.isLoggedIn()) {
                callbacks.onDoubleTapCollect()
            }
        }
    }
}
