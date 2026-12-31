package per.goweii.wanandroid.feature.reader.delegate

import android.annotation.SuppressLint
import android.view.View
import per.goweii.wanandroid.databinding.ActivityReaderBinding
import per.goweii.wanandroid.feature.main.utils.FloatIconTouchListener
import per.goweii.wanandroid.ui.motion.MotionFraction
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.widget.CollectView

/**
 * 阅读页左下角 M3 Speed-Dial 浮球：展开/收起动效与图标气泡提示动画。
 */
class ReaderFloatIconsDelegate(private val binding: ActivityReaderBinding) {
    
    private val motion = UiMotion(binding.root.context)
    private val menu = MotionFraction(motion, 0f, ::renderMenu)
    private var touchListener: FloatIconTouchListener? = null
    var isVisible: Boolean = false
        private set
    
    inner class FloatIcon(val container: View, val icon: View, val tip: View) {
        private val tipMotion = MotionFraction(motion, 0f) { p ->
            val sign = if (tip.layoutDirection == View.LAYOUT_DIRECTION_RTL) 1 else -1
            tip.visibility = if (p == 0f) View.INVISIBLE else View.VISIBLE
            tip.alpha = p
            tip.translationX = sign * (1f - p) * 8f * tip.resources.displayMetrics.density
        }
        
        fun showTip(show: Boolean) = tipMotion.moveTo(if (show) 1f else 0f)
        fun clearTip() = tipMotion.snap(0f)
    }
    
    val icons: List<FloatIcon> by lazy {
        val btn = binding.layoutReaderFloatBtn
        listOf(
            FloatIcon(btn.rlIconCollect, btn.cvCollect, btn.tvCollectTip),
            FloatIcon(btn.rlIconReadLater, btn.aivReadLater, btn.tvReadLaterTip),
            FloatIcon(btn.rlIconListen, btn.aivListen, btn.tvListenTip),
            FloatIcon(btn.rlIconOpen, btn.aivOpen, btn.tvOpenTip),
            FloatIcon(btn.rlIconShare, btn.aivShare, btn.tvShareTip),
        )
    }
    
    fun iconFor(view: View?): FloatIcon? = icons.firstOrNull { it.icon == view }
    
    fun showTip(floatIconOnTouched: FloatIcon?) {
        icons.forEach { it.showTip(isVisible && it === floatIconOnTouched) }
    }
    
    private fun renderMenu(progress: Float) {
        val btn = binding.layoutReaderFloatBtn
        btn.ivClose.visibility = if (progress > 0f) View.VISIBLE else View.INVISIBLE
        btn.ivClose.rotation = -45f * (1f - progress)
        btn.ivClose.alpha = progress
        btn.rl.alpha = 1f - progress
        icons.forEachIndexed { index, item ->
            // 共用一个进度，最后两项合组，反向收拢时沿原路径返回。
            val delay = index.coerceAtMost(3) * 0.06f
            val p = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
            val row = item.container
            row.visibility = if (p > 0f) View.VISIBLE else View.INVISIBLE
            row.translationY = -row.height * (index + 1) * p
            row.alpha = p
            item.icon.isEnabled = isVisible && p >= 0.5f
        }
    }
    
    fun toggle() {
        isVisible = !isVisible
        if (!isVisible) showTip(null)
        menu.moveTo(
            if (isVisible) 1f else 0f,
            if (isVisible) motion.medium else motion.exit,
            motion.standard,
            animate = binding.root.isLaidOut,
        )
    }
    
    fun cancelAnimations() {
        touchListener?.cancel()
        menu.finish()
        icons.forEach { it.clearTip() }
    }
    
    interface Callbacks {
        fun onShare()
        fun onReadLater()
        fun onOpenOriginal()
        fun onListen()
        fun isLoggedIn(): Boolean
        fun onCollectChecked(checked: Boolean)
        fun onCollectBlocked()
        fun onDoubleTapCollect()
    }
    
    @SuppressLint("ClickableViewAccessibility")
    fun bindControls(callbacks: Callbacks) {
        val btn = binding.layoutReaderFloatBtn
        val touchIcons = icons.map { FloatIconTouchListener.Icon(it.icon) }
        touchListener = FloatIconTouchListener(
            touchIcons,
            object : FloatIconTouchListener.OnFloatTouchedListener {
                override fun onTouched(v: View?) = showTip(iconFor(v))
            },
        )
        btn.vBack.setOnTouchListener(touchListener)
        btn.vBack.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> renderMenu(menu.value) }
        btn.vBack.setOnClickListener { toggle() }
        btn.vBack.setOnLongClickListener {
            if (!isVisible) toggle()
            true
        }
        btn.aivShare.setOnClickListener {
            callbacks.onShare()
            if (isVisible) toggle()
        }
        btn.aivReadLater.setOnClickListener {
            callbacks.onReadLater()
            if (isVisible) toggle()
        }
        btn.aivOpen.setOnClickListener {
            callbacks.onOpenOriginal()
            if (isVisible) toggle()
        }
        btn.cvCollect.setOnClickListener(CollectView.OnClickListener { view ->
            if (!callbacks.isLoggedIn()) {
                callbacks.onCollectBlocked()
                if (isVisible) toggle()
                return@OnClickListener
            }
            callbacks.onCollectChecked(view.isChecked)
            if (isVisible) toggle()
        })
        btn.aivListen.setOnClickListener {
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
