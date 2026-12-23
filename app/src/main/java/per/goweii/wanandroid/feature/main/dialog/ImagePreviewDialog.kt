package per.goweii.wanandroid.feature.main.dialog

import android.animation.Animator
import android.animation.AnimatorSet
import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import coil3.dispose
import coil3.load
import coil3.request.allowHardware
import coil3.request.error
import coil3.request.placeholder
import coil3.request.transformations
import per.goweii.anylayer.dialog.DialogLayer
import per.goweii.anylayer.utils.AnimatorHelper
import per.goweii.anylayer.widget.SwipeLayout
import per.goweii.refactory.ext.applySystemBarsPadding
import per.goweii.refactory.image.CoilScaleDownTransformation
import per.goweii.refactory.image.ImageProgressInterceptor
import per.goweii.refactory.image.ImageProgressListener
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.ext.gone
import per.goweii.wanandroid.core.util.ext.visible
import per.goweii.wanandroid.widget.ImagePreviewView

/**
 * 单图预览弹窗（基于 Coil 3 + [ImageProgressInterceptor] + [CoilScaleDownTransformation]，
 * 强制 `allowHardware(false)` 保证长按菜单保存相册与识别二维码安全读取像素）。
 */
class ImagePreviewDialog(
    context: Context,
    private val imageUrl: String,
) : DialogLayer(context) {

    private var imageMenuDialog: ImageMenuDialog? = null
    private var progressListener: ImageProgressListener? = null

    init {
        setBackgroundDimAmount(1f)
        setInterceptKeyEvent(true)
        setCancelableOnClickKeyBack(true)
        setContentView(R.layout.dialog_image_preview)
        setContentAnimator(object : AnimatorCreator {
            override fun createInAnimator(target: View): Animator {
                val llBar = requireView<LinearLayout>(R.id.dialog_image_preview_ll_bar)
                val dl = requireView<SwipeLayout>(R.id.dialog_image_preview_dl)
                return AnimatorSet().apply {
                    playTogether(
                        AnimatorHelper.createTopInAnim(llBar),
                        AnimatorHelper.createZoomAlphaInAnim(dl),
                    )
                }
            }

            override fun createOutAnimator(target: View): Animator {
                val llBar = requireView<LinearLayout>(R.id.dialog_image_preview_ll_bar)
                val dl = requireView<SwipeLayout>(R.id.dialog_image_preview_dl)
                return AnimatorSet().apply {
                    playTogether(
                        AnimatorHelper.createTopOutAnim(llBar),
                        AnimatorHelper.createZoomAlphaOutAnim(dl),
                    )
                }
            }
        })
    }

    private val llBar by lazy { requireView<LinearLayout>(R.id.dialog_image_preview_ll_bar) }
    private val ivClose by lazy { requireView<ImageView>(R.id.dialog_image_preview_iv_close) }
    private val ipv by lazy { requireView<ImagePreviewView>(R.id.dialog_image_preview_pv) }
    private val dl by lazy { requireView<SwipeLayout>(R.id.dialog_image_preview_dl) }
    private val tvTip by lazy { requireView<TextView>(R.id.dialog_image_preview_tv_tip) }

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    override fun onAttach() {
        super.onAttach()
        llBar.applySystemBarsPadding(left = true, top = true, right = true)
        ivClose.setOnClickListener { dismiss() }
        ipv.onImagePreviewListener = object : ImagePreviewView.OnImagePreviewListener {
            override fun onTap() {
                dismiss()
            }

            override fun onTouching1() {
                if (ipv.isShown) {
                    dl.setSwipeDirection(SwipeLayout.Direction.BOTTOM)
                }
            }

            override fun onTouching2() {
                if (ipv.isShown) {
                    dl.setSwipeDirection(0)
                }
            }

            override fun onTouchingUp() {
                if (ipv.isShown) {
                    dl.setSwipeDirection(SwipeLayout.Direction.BOTTOM)
                }
            }

            override fun onLongClick() {
                imageMenuDialog?.dismiss()
                ImageMenuDialog.create(activity, ipv) {
                    imageMenuDialog = it
                }
            }
        }

        val listener = ImageProgressListener { progress ->
            tvTip.post { updateProgressTip(progress) }
        }
        progressListener = listener
        ImageProgressInterceptor.addListener(imageUrl, listener)
        updateProgressTip(0f)

        ipv.load(imageUrl) {
            placeholder(R.drawable.shape_image_perview_place_holder)
            error(R.drawable.shape_image_perview_place_holder)
            allowHardware(false)
            transformations(CoilScaleDownTransformation())
            listener(
                onSuccess = { _, _ ->
                    ImageProgressInterceptor.removeListener(imageUrl, listener)
                    updateProgressTip(1f)
                },
                onError = { _, _ ->
                    ImageProgressInterceptor.removeListener(imageUrl, listener)
                    updateProgressTip(-1f)
                },
            )
        }

        dl.setSwipeDirection(SwipeLayout.Direction.BOTTOM)
        dl.setOnSwipeListener(object : SwipeLayout.OnSwipeListener {
            override fun onStart(direction: Int, fraction: Float) {
                imageMenuDialog?.dismiss()
            }

            override fun onSwiping(direction: Int, fraction: Float) {
                viewHolder.background.alpha = 1f - fraction
                llBar.translationY = -llBar.bottom * fraction
            }

            override fun onEnd(direction: Int, fraction: Float) {
                if (fraction == 1f) {
                    dl.post { dismiss(false) }
                }
            }
        })
    }

    override fun onDetach() {
        progressListener?.let { ImageProgressInterceptor.removeListener(imageUrl, it) }
        progressListener = null
        ipv.dispose()
        super.onDetach()
    }

    private fun updateProgressTip(progress: Float) {
        if (!isShown) return
        when {
            progress >= 1f -> {
                tvTip.gone()
                tvTip.text = activity.getString(R.string.loaded_successfully)
            }

            progress < 0f -> {
                tvTip.visible()
                tvTip.text = activity.getString(R.string.loaded_failed)
            }

            progress == 0f -> {
                tvTip.visible()
                tvTip.text = activity.getString(R.string.loading)
            }

            else -> {
                tvTip.visible()
                tvTip.text = activity.getString(R.string.loading_n_percent, (progress * 100).toInt())
            }
        }
    }
}
