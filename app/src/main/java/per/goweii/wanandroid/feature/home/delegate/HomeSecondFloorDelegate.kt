package per.goweii.wanandroid.feature.home.delegate

import android.animation.Animator
import android.animation.ObjectAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.core.view.doOnNextLayout
import androidx.fragment.app.Fragment
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.FragmentHomeBinding
import per.goweii.wanandroid.feature.book.fragment.BookFragment
import per.goweii.wanandroid.feature.main.utils.BottomDrawerViewOutlineProvider
import per.goweii.wanandroid.ui.widget.CropImageView
import per.goweii.wanandroid.ui.widget.refresh.ShiciRefreshHeader

/**
 * 首页二楼（教程抽屉）：下拉触发、拖动跟随、开合回调与返回键处理。
 *
 * 完整保留原版二楼手势、触觉反馈、抽屉圆角过渡与返回键拦截逻辑，适配 [FragmentHomeBinding]。
 */
class HomeSecondFloorDelegate(
    private val fragment: Fragment,
    private val binding: FragmentHomeBinding,
    private val onStatusIconsChanged: () -> Unit,
    private val onSecondFloorExpandedChanged: (Boolean) -> Unit,
    private val onTranslateBottomBar: (Float) -> Unit,
    private val onBannerAutoPlay: (Boolean) -> Unit,
) {
    private var bookFragment: BookFragment? = null
    private var onBackPressedCallback: OnBackPressedCallback? = null
    private var abcAnim: Animator? = null
    private var enteringSecondFloor = false
    
    fun setup() {
        val hostActivity = fragment.activity ?: return
        val shiciRefreshHeader = binding.srl.getRefreshHeader() as? ShiciRefreshHeader
        // 下拉默认露出 M3 浅/深色表面背景，诗词刷新头使用 colorOnSurfaceVariant 确保日夜模式均清晰可读。
        shiciRefreshHeader?.setColor(
            binding.srl.themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant),
        )
        
        val existingBook =
            fragment.childFragmentManager.findFragmentByTag(BookFragment::class.java.name) as? BookFragment
        bookFragment = existingBook
            ?: BookFragment().also { created ->
                fragment.childFragmentManager.beginTransaction()
                    .add(R.id.fl_dl_second_floor, created, BookFragment::class.java.name)
                    .hide(created)
                    .commitAllowingStateLoss()
            }
        
        val backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                binding.dl.open(300)
            }
        }
        onBackPressedCallback = backCallback
        hostActivity.onBackPressedDispatcher.addCallback(fragment.viewLifecycleOwner, backCallback)
        
        binding.flDlSecondFloor.setPadding(0, 0, 0, binding.dl.getCloseHeight())
        binding.ivSecondFloorBackground.autoMoveDuration = 20_000
        binding.ivSecondFloorBackground.smoothMoveAnimDuration = 0
        binding.ivSecondFloorBackground.setCropScale(1.3f)
        binding.ivSecondFloorBackground.setCropType(CropImageView.CropType.CENTER)
        binding.vDlContentMask.setOnClickListener {
            binding.dl.open(300)
        }
        binding.dl.setEnable(true)
        binding.dl.setDraggable(false)
        binding.dl.onClosed {
            onStatusIconsChanged()
            onBackPressedCallback?.isEnabled = true
            binding.vDlContentMask.isClickable = true
            binding.dl.setDraggable(true)
            binding.ivSecondFloorBackground.setAutoMove(true)
            onBannerAutoPlay(false)
        }
        binding.dl.onOpened {
            if (enteringSecondFloor) return@onOpened
            onSecondFloorExpandedChanged(false)
            onStatusIconsChanged()
            onBackPressedCallback?.isEnabled = false
            binding.vDlContentMask.isClickable = false
            binding.dl.setDraggable(false)
            bookFragment?.let { bf ->
                if (bf.isAdded && !bf.isHidden) {
                    fragment.childFragmentManager.beginTransaction()
                        .hide(bf)
                        .commitAllowingStateLoss()
                }
            }
            binding.ivSecondFloorBackground.setAutoMove(false)
            onBannerAutoPlay(true)
        }
        binding.dl.onDragStart {
            onBannerAutoPlay(false)
        }
        binding.dl.onDragEnd { }
        
        val outlineProvider =
            BottomDrawerViewOutlineProvider(fragment.resources.getDimension(R.dimen.round_radius))
        outlineProvider.setToView(binding.flDlContent)
        binding.dl.onDragging { f ->
            onTranslateBottomBar(f)
            binding.flDlSecondFloor.alpha = f
            val minScale = 0.95f
            val scale = minScale + f * (1f - minScale)
            binding.flDlSecondFloor.pivotX = binding.flDlSecondFloor.width * 0.5f
            binding.flDlSecondFloor.pivotY = 0f
            binding.flDlSecondFloor.scaleX = scale
            binding.flDlSecondFloor.scaleY = scale
            outlineProvider.updateFaction(f)
            val bgScale = 1.3f
            binding.ivSecondFloorBackground.setCropScale(bgScale + (1f - f) * (1f - bgScale))
            if (abcAnim == null || abcAnim?.isRunning != true) {
                binding.topBar.translationY = -binding.topBar.height * f
            }
            val fromFraction = 0.6f
            if (f < fromFraction) {
                binding.srl.alpha = 1f
                binding.vDlContentMask.alpha = 0f
                binding.vDlContentHandle.alpha = 0f
            } else {
                val fa = (f - fromFraction) / (1f - fromFraction)
                binding.vDlContentMask.alpha = fa
                binding.vDlContentHandle.alpha = fa
            }
            binding.srl.visibility = if (f == 1f) View.INVISIBLE else View.VISIBLE
        }
        
        binding.srl.setOnMultiListener(object : SimpleMultiListener() {
            private var isSecondFloor = false
            
            override fun onHeaderMoving(
                header: RefreshHeader,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                headerHeight: Int,
                maxDragHeight: Int,
            ) {
                super.onHeaderMoving(
                    header,
                    isDragging,
                    percent,
                    offset,
                    headerHeight,
                    maxDragHeight
                )
                if (!isDragging) return
                val secondPercent = 1.5f
                if (percent > secondPercent) {
                    if (!isSecondFloor) {
                        isSecondFloor = true
                        val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            HapticFeedbackConstants.GESTURE_START
                        } else {
                            HapticFeedbackConstants.VIRTUAL_KEY
                        }
                        binding.srl.performHapticFeedback(haptic)
                        abcAnim?.cancel()
                        abcAnim = ObjectAnimator.ofFloat(
                            binding.topBar,
                            "translationY",
                            binding.topBar.translationY,
                            -binding.topBar.height.toFloat(),
                        ).also { it.start() }
                        shiciRefreshHeader?.setTextAndHideIcon(fragment.getString(R.string.release_into_the_book_tutorial))
                    }
                } else if (isSecondFloor) {
                    isSecondFloor = false
                    abcAnim?.cancel()
                    abcAnim = ObjectAnimator.ofFloat(
                        binding.topBar,
                        "translationY",
                        binding.topBar.translationY,
                        0f,
                    ).also { it.start() }
                    shiciRefreshHeader?.restoreToCurrState()
                }
            }
            
            override fun onHeaderReleased(
                header: RefreshHeader,
                headerHeight: Int,
                maxDragHeight: Int
            ) {
                super.onHeaderReleased(header, headerHeight, maxDragHeight)
                if (!isSecondFloor) return
                isSecondFloor = false
                abcAnim?.cancel()
                abcAnim = ObjectAnimator.ofFloat(
                    binding.topBar,
                    "translationY",
                    binding.topBar.translationY,
                    -binding.topBar.height.toFloat(),
                ).apply {
                    duration = 300L
                    start()
                }
                binding.srl.closeHeaderOrFooter()
                binding.srl.finishRefresh()
                enteringSecondFloor = true
                onSecondFloorExpandedChanged(true)
                binding.dl.doOnNextLayout {
                    if (!enteringSecondFloor || fragment.view == null) return@doOnNextLayout
                    enteringSecondFloor = false
                    binding.dl.close(300)
                }
                binding.dl.requestLayout()
                bookFragment?.let { bf ->
                    if (bf.isAdded) {
                        fragment.childFragmentManager.beginTransaction()
                            .show(bf)
                            .commitAllowingStateLoss()
                    }
                }
            }
        })
    }
    
    /** `CloseSecondFloor` 时取消“进入二楼”的挂起状态。 */
    fun resetEntering() {
        enteringSecondFloor = false
    }
    
    /** 视图销毁时取消动画并释放状态。 */
    fun release() {
        enteringSecondFloor = false
        abcAnim?.cancel()
        abcAnim = null
    }
}
