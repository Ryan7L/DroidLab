package per.goweii.wanandroid.feature.main.dialog

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import coil3.dispose
import coil3.load
import coil3.request.allowHardware
import coil3.request.error
import coil3.request.placeholder
import coil3.request.transformations
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.image.CoilScaleDownTransformation
import per.goweii.wanandroid.core.image.ImageProgressInterceptor
import per.goweii.wanandroid.core.image.ImageProgressListener
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.gone
import per.goweii.wanandroid.core.ext.visible
import per.goweii.wanandroid.databinding.DialogImagePreviewBinding
import per.goweii.wanandroid.ui.widget.ImagePreviewView

/**
 * 单图全屏预览弹窗（基于 [BaseBindingDialogFragment] + Coil 3 + [ImageProgressInterceptor] +
 * [CoilScaleDownTransformation]，完整适配全屏 Edge-to-Edge 与浅色系统栏图标）。
 */
class ImagePreviewDialog :
    BaseBindingDialogFragment<DialogImagePreviewBinding>(DialogImagePreviewBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true
    override val dimAmount: Float = 1f
    override val darkBackgroundScrim: Boolean = true

    private var imageUrl: String = ""
    private var imageMenuDialog: ImageMenuDialog? = null
    private var progressListener: ImageProgressListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        imageUrl = arguments?.getString(ARG_IMAGE_URL).orEmpty()
        if (imageUrl.isBlank()) {
            dismissAllowingStateLoss()
        }
    }

    override fun applyInsets() {
        binding.dialogImagePreviewLlBar.applySystemBarsPadding(left = true, top = true, right = true)
        binding.dialogImagePreviewTvTip.applySystemBarsPadding(left = true, right = true, bottom = true)
    }

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    override fun initView(savedInstanceState: Bundle?) {
        if (imageUrl.isBlank()) return

        binding.dialogImagePreviewIvClose.setOnClickListener { dismissAllowingStateLoss() }
        binding.dialogImagePreviewPv.onImagePreviewListener =
            object : ImagePreviewView.OnImagePreviewListener {
                override fun onTap() {
                    dismissAllowingStateLoss()
                }

                override fun onTouching1() = Unit
                override fun onTouching2() = Unit
                override fun onTouchingUp() = Unit

                override fun onLongClick() {
                    imageMenuDialog?.dismissAllowingStateLoss()
                    ImageMenuDialog.create(
                        context = requireContext(),
                        iv = binding.dialogImagePreviewPv,
                        fragmentManager = childFragmentManager,
                    ) {
                        imageMenuDialog = it
                    }
                }
            }

        val listener = ImageProgressListener { progress ->
            view?.post { updateProgressTip(progress) }
        }
        progressListener = listener
        ImageProgressInterceptor.addListener(imageUrl, listener)
        updateProgressTip(0f)

        binding.dialogImagePreviewPv.load(imageUrl) {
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
    }

    override fun onDestroyView() {
        progressListener?.let { ImageProgressInterceptor.removeListener(imageUrl, it) }
        progressListener = null
        binding.dialogImagePreviewPv.dispose()
        imageMenuDialog = null
        super.onDestroyView()
    }

    private fun updateProgressTip(progress: Float) {
        if (view == null || !isAdded) return
        when {
            progress >= 1f -> {
                binding.dialogImagePreviewTvTip.gone()
                binding.dialogImagePreviewTvTip.text = getString(R.string.loaded_successfully)
            }

            progress < 0f -> {
                binding.dialogImagePreviewTvTip.visible()
                binding.dialogImagePreviewTvTip.text = getString(R.string.loaded_failed)
            }

            progress == 0f -> {
                binding.dialogImagePreviewTvTip.visible()
                binding.dialogImagePreviewTvTip.text = getString(R.string.loading)
            }

            else -> {
                binding.dialogImagePreviewTvTip.visible()
                binding.dialogImagePreviewTvTip.text =
                    getString(R.string.loading_n_percent, (progress * 100).toInt())
            }
        }
    }

    companion object {
        private const val TAG = "ImagePreviewDialog"
        private const val ARG_IMAGE_URL = "arg_image_url"

        fun show(context: Context, imageUrl: String) {
            ImagePreviewDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_IMAGE_URL, imageUrl)
                }
            }.showSafely(context, TAG)
        }
    }
}
