package per.goweii.wanandroid.feature.main.dialog

import android.annotation.SuppressLint
import android.content.Context
import android.content.DialogInterface
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.widget.ImageView
import android.widget.RelativeLayout
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import per.goweii.wanandroid.databinding.DialogAdvertBinding
import per.goweii.wanandroid.feature.main.dialog.AdvertDialog.Companion.COUNTDOWN_TICK_MS
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.ui.widget.ParallaxStackLayout
import kotlin.time.Duration.Companion.milliseconds

/**
 * 首页全屏活动广告弹窗（M3 24dp 圆角海报卡 + 原生 M3 环形倒计时关闭按钮 + Edge-to-Edge 安全区避让）。
 */
class AdvertDialog :
    BaseBindingDialogFragment<DialogAdvertBinding>(DialogAdvertBinding::inflate) {
    
    override val fullScreenEdgeToEdge: Boolean = true
    
    private var advert: AdvertDto? = null
    private var onShowCallback: (() -> Unit)? = null
    private var onDismissCallback: (() -> Unit)? = null
    private var countdownJob: Job? = null
    private var previousOrientation: Int? = null
    private var dismissNotified: Boolean = false
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
        if (advert == null) {
            dismissAllowingStateLoss()
        }
    }
    
    override fun applyInsets() {
        binding.dialogAdvertPsl.applySystemBarsPadding(left = true, top = true, right = true)
        binding.dialogAdvertRlClose.applySystemBarsPadding(left = true, right = true, bottom = true)
    }
    
    @SuppressLint("SourceLockedOrientationActivity")
    override fun initView(savedInstanceState: Bundle?) {
        val data = advert ?: run {
            dismissAllowingStateLoss()
            return
        }
        
        activity?.let { hostActivity ->
            previousOrientation = hostActivity.requestedOrientation
            hostActivity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        
        binding.dialogAdvertIvClose.setOnClickListener {
            dismissAllowingStateLoss()
        }
        
        val durationMs = data.duration.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        binding.dialogAdvertPbClose.isVisible = durationMs > 0
        if (durationMs > 0) {
            binding.dialogAdvertPbClose.max = durationMs
            binding.dialogAdvertPbClose.progress = durationMs
        }
        
        val psl = binding.dialogAdvertPsl
        psl.removeAllViews()
        fillBySingleImage(psl, data.imageUrl)
        
        onShowCallback?.invoke()
        onShowCallback = null
        
        if (durationMs > 0) {
            startCloseCountdown(durationMs)
        }
    }
    
    override fun onDestroyView() {
        countdownJob?.cancel()
        countdownJob = null
        restoreOrientation()
        super.onDestroyView()
    }
    
    override fun onDismiss(dialog: DialogInterface) {
        restoreOrientation()
        super.onDismiss(dialog)
        if (!dismissNotified) {
            dismissNotified = true
            onDismissCallback?.invoke()
            onDismissCallback = null
        }
    }
    
    private fun restoreOrientation() {
        val orientation = previousOrientation ?: return
        previousOrientation = null
        activity?.requestedOrientation = orientation
    }
    
    private fun handleRouteTo() {
        val route = advert?.route
        if (route.isNullOrEmpty()) return
        Router.routeTo(route)
        dismissAllowingStateLoss()
    }
    
    private fun fillBySingleImage(psl: ParallaxStackLayout, url: String) {
        val density = resources.displayMetrics.density
        val marginH = (24 * density).toInt()
        val card = MaterialCardView(psl.context).apply {
            radius = 24 * density
            cardElevation = 10 * density
            strokeWidth = 0
            setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
            setOnClickListener { handleRouteTo() }
        }
        val imageView = ImageView(psl.context).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        card.addView(
            imageView,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
        val childLp = ParallaxStackLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginStart = marginH
            marginEnd = marginH
        }
        psl.addView(card, childLp)
        ImageLoader.raw(imageView, url)
    }
    
    /**
     * 使用单调时钟的协程倒计时，而非 ValueAnimator：业务计时不能受系统 ANIMATOR_DURATION_SCALE=0 影响。
     * 剩余时间每 [COUNTDOWN_TICK_MS] 刷新一次进度环，到 0 时自动关闭。
     */
    private fun startCloseCountdown(durationMs: Int) {
        countdownJob?.cancel()
        val startedAtMs = SystemClock.elapsedRealtime()
        countdownJob = viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                val elapsedMs = SystemClock.elapsedRealtime() - startedAtMs
                val remainingMs = (durationMs - elapsedMs).coerceAtLeast(0L).toInt()
                binding.dialogAdvertPbClose.max = durationMs
                binding.dialogAdvertPbClose.progress = remainingMs
                if (remainingMs <= 0) {
                    if (isAdded) dismissAllowingStateLoss()
                    return@launch
                }
                delay(COUNTDOWN_TICK_MS.milliseconds)
            }
        }
    }
    
    companion object {
        private const val TAG = "AdvertDialog"
        private const val COUNTDOWN_TICK_MS = 50L
        
        fun show(
            context: Context,
            advert: AdvertDto,
            onShow: () -> Unit = {},
            onDismiss: () -> Unit = {},
        ): Boolean {
            val dialog = AdvertDialog().apply {
                this.advert = advert
                this.onShowCallback = onShow
                this.onDismissCallback = onDismiss
            }
            return dialog.showSafely(context, TAG)
        }
    }
}
