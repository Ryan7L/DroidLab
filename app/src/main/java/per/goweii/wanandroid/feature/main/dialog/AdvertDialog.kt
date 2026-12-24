package per.goweii.wanandroid.feature.main.dialog

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.DialogInterface
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.RelativeLayout
import per.goweii.wanandroid.base.BaseBindingDialogFragment
import per.goweii.wanandroid.ext.applySystemBarsPadding
import per.goweii.wanandroid.ext.showSafely
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.core.util.display.DisplayInfoUtils
import per.goweii.wanandroid.databinding.DialogAdvertBinding
import per.goweii.wanandroid.feature.home.model.ImageBean
import per.goweii.wanandroid.feature.main.model.AdvertBean
import per.goweii.wanandroid.utils.ImageLoader
import per.goweii.wanandroid.widget.ParallaxStackLayout

/**
 * 首页全屏活动广告弹窗（[BaseBindingDialogFragment] + Edge-to-Edge 系统栏避让 + 倒计时关闭）。
 */
class AdvertDialog :
    BaseBindingDialogFragment<DialogAdvertBinding>(DialogAdvertBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true

    private var advertBean: AdvertBean? = null
    private var onShowCallback: (() -> Unit)? = null
    private var onDismissCallback: (() -> Unit)? = null
    private var closeAnimator: ValueAnimator? = null
    private var previousOrientation: Int? = null
    private var dismissNotified: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
        if (advertBean == null) {
            dismissAllowingStateLoss()
        }
    }

    override fun applyInsets() {
        binding.dialogAdvertPsl.applySystemBarsPadding(left = true, top = true, right = true)
        binding.dialogAdvertRlClose.applySystemBarsPadding(left = true, right = true, bottom = true)
    }

    @SuppressLint("SourceLockedOrientationActivity")
    override fun initView(savedInstanceState: Bundle?) {
        val bean = advertBean ?: run {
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

        if (bean.duration > 0) {
            binding.dialogAdvertPbClose.visibility = View.VISIBLE
            binding.dialogAdvertPbClose.max = bean.duration
            binding.dialogAdvertPbClose.progress = bean.duration
        } else {
            binding.dialogAdvertPbClose.visibility = View.INVISIBLE
        }

        val psl = binding.dialogAdvertPsl
        psl.removeAllViews()
        val images = bean.images
        if (images.isNullOrEmpty()) {
            fillBySingleImage(psl, bean.image)
        } else {
            fillByMultiImages(psl, images)
        }

        onShowCallback?.invoke()
        onShowCallback = null

        if (bean.duration > 0) {
            startCloseAnimator(bean.duration)
        }
    }

    override fun onDestroyView() {
        closeAnimator?.cancel()
        closeAnimator = null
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
        val route = advertBean?.route
        if (TextUtils.isEmpty(route)) return
        Router.routeTo(route)
        dismissAllowingStateLoss()
    }

    private fun fillBySingleImage(psl: ParallaxStackLayout, url: String?) {
        val layoutParams = psl.layoutParams as RelativeLayout.LayoutParams
        layoutParams.addRule(RelativeLayout.ABOVE, R.id.dialog_advert_rl_close)
        val imageView = ImageView(requireContext()).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            val p32 = ResUtils.getDimens(R.dimen.margin_middle).toInt()
            val p16 = ResUtils.getDimens(R.dimen.margin_def).toInt()
            setPadding(p32, p32, p32, p16)
            setOnClickListener { handleRouteTo() }
        }
        ImageLoader.roundImage(imageView, url, ResUtils.getDimens(R.dimen.round_radius).toInt())
        psl.addView(
            imageView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    @SuppressLint("RtlHardcoded")
    private fun fillByMultiImages(psl: ParallaxStackLayout, images: List<ImageBean>) {
        val display = DisplayInfoUtils.getInstance()
        for (imageBean in images) {
            val imageView = ImageView(requireContext())
            val layoutParams = ParallaxStackLayout.LayoutParams(0, 0)
            layoutParams.width = when (imageBean.width) {
                ViewGroup.LayoutParams.MATCH_PARENT -> ViewGroup.LayoutParams.MATCH_PARENT
                ViewGroup.LayoutParams.WRAP_CONTENT -> ViewGroup.LayoutParams.WRAP_CONTENT
                else -> (0.5f + display.dp2px(imageBean.width.toFloat())).toInt()
            }
            layoutParams.height = when (imageBean.height) {
                ViewGroup.LayoutParams.MATCH_PARENT -> ViewGroup.LayoutParams.MATCH_PARENT
                ViewGroup.LayoutParams.WRAP_CONTENT -> ViewGroup.LayoutParams.WRAP_CONTENT
                else -> (0.5f + display.dp2px(imageBean.height.toFloat())).toInt()
            }
            val isWrapW = layoutParams.width == ViewGroup.LayoutParams.WRAP_CONTENT
            val isWrapH = layoutParams.height == ViewGroup.LayoutParams.WRAP_CONTENT
            val isMatchW = layoutParams.width == ViewGroup.LayoutParams.MATCH_PARENT
            val isMatchH = layoutParams.height == ViewGroup.LayoutParams.MATCH_PARENT
            when {
                (isWrapW && !isWrapH) || (isWrapH && !isWrapW) -> {
                    imageView.scaleType = ImageView.ScaleType.FIT_XY
                    imageView.adjustViewBounds = true
                }

                isMatchW && isMatchH -> {
                    imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                    imageView.adjustViewBounds = false
                }

                else -> {
                    imageView.scaleType = ImageView.ScaleType.FIT_CENTER
                    imageView.adjustViewBounds = false
                }
            }
            when (imageBean.gravity) {
                "center_top" -> layoutParams.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                "center_bottom" -> layoutParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                "center_left" -> layoutParams.gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                "center_right" -> layoutParams.gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                "top_left" -> layoutParams.gravity = Gravity.LEFT or Gravity.TOP
                "bottom_left" -> layoutParams.gravity = Gravity.LEFT or Gravity.BOTTOM
                "top_right" -> layoutParams.gravity = Gravity.RIGHT or Gravity.TOP
                "bottom_right" -> layoutParams.gravity = Gravity.RIGHT or Gravity.BOTTOM
                "center" -> layoutParams.gravity = Gravity.CENTER
            }
            layoutParams.leftMargin = (0.5f + display.dp2px(imageBean.marginLeft.toFloat())).toInt()
            layoutParams.rightMargin = (0.5f + display.dp2px(imageBean.marginRight.toFloat())).toInt()
            layoutParams.topMargin = (0.5f + display.dp2px(imageBean.marginTop.toFloat())).toInt()
            layoutParams.bottomMargin = (0.5f + display.dp2px(imageBean.marginBottom.toFloat())).toInt()
            layoutParams.deviationX = display.dp2px(imageBean.deviationX.toFloat())
            layoutParams.deviationY = display.dp2px(imageBean.deviationY.toFloat())
            layoutParams.rotationX = imageBean.rotationX.toFloat()
            layoutParams.rotationY = imageBean.rotationY.toFloat()
            layoutParams.rotationZ = imageBean.rotationZ.toFloat()
            psl.addView(imageView, layoutParams)
            ImageLoader.raw(imageView, imageBean.url)
        }
        psl.setOnClickListener { handleRouteTo() }
    }

    private fun startCloseAnimator(durationMs: Int) {
        closeAnimator?.cancel()
        closeAnimator = ValueAnimator.ofInt(durationMs, 0).apply {
            interpolator = LinearInterpolator()
            duration = durationMs.toLong()
            addUpdateListener { animation ->
                if (view != null) {
                    binding.dialogAdvertPbClose.max = durationMs
                    binding.dialogAdvertPbClose.progress = animation.animatedValue as Int
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isAdded) {
                        dismissAllowingStateLoss()
                    }
                }
            })
            start()
        }
    }

    companion object {
        private const val TAG = "AdvertDialog"

        fun show(
            context: Context,
            advertBean: AdvertBean,
            onShow: () -> Unit = {},
            onDismiss: () -> Unit = {},
        ): Boolean {
            val dialog = AdvertDialog().apply {
                this.advertBean = advertBean
                this.onShowCallback = onShow
                this.onDismissCallback = onDismiss
            }
            return dialog.showSafely(context, TAG)
        }
    }
}
