package per.goweii.wanandroid.feature.main.dialog

import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.R
import android.content.Context
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.LayoutRes
import androidx.core.graphics.createBitmap
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.permission.PermissionHelper
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.core.util.shareBitmapAsync
import per.goweii.wanandroid.databinding.DialogCardShareBinding
import per.goweii.wanandroid.ui.motion.applyOverlayMotion

/**
 * 卡片二维码分享全屏弹窗（M3 视觉重构版：双胶囊底部操作栏 + 完整 Edge-to-Edge 避让）。
 */
class CardShareDialog :
    BaseBindingDialogFragment<DialogCardShareBinding>(DialogCardShareBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true

    private var bindData: ((View) -> Unit)? = null

    override fun applyInsets() {
        binding.dialogCardShareNsvCard.applySystemBarsPadding(left = true, top = true, right = true)
        binding.dialogCardShareLlBtn.applySystemBarsPadding(left = true, right = true, bottom = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        applyOverlayMotion(savedInstanceState)
        val layoutId = arguments?.getInt(ARG_LAYOUT_ID, 0) ?: 0
        val binder = bindData
        if (layoutId == 0 || binder == null) {
            dismissAllowingStateLoss()
            return
        }

        val dismissListener = View.OnClickListener { dismissAllowingStateLoss() }
        binding.dialogCardShareRlContent.setOnClickListener(dismissListener)
        binding.dialogCardShareFlCard.setOnClickListener(dismissListener)
        binding.dialogCardShareSrlCard.setOnClickListener(dismissListener)
        binding.dialogCardShareNsvCard.setOnClickListener(dismissListener)
        binding.dialogCardShareLlCard.setOnClickListener(dismissListener)
        binding.dialogCardShareLlBtn.setOnClickListener(dismissListener)

        binding.dialogCardShareIvAlbum.setOnClickListener {
            val bitmap = createCardBitmap()
            dismissAllowingStateLoss()
            if (bitmap != null) {
                saveBitmap(bitmap)
            }
        }
        binding.dialogCardShareIvShare.setOnClickListener {
            val bitmap = createCardBitmap()
            dismissAllowingStateLoss()
            if (bitmap != null) {
                shareBitmap(bitmap)
            }
        }

        val cardChild = LayoutInflater.from(binding.dialogCardShareLlCard.context)
            .inflate(layoutId, binding.dialogCardShareLlCard, false)
        cardChild.isClickable = true
        binding.dialogCardShareLlCard.removeAllViews()
        binding.dialogCardShareLlCard.addView(cardChild)
        binder.invoke(cardChild)
    }

    override fun onDestroyView() {
        binding.dialogCardShareLlCard.removeAllViews()
        super.onDestroyView()
    }

    private fun createCardBitmap(): Bitmap? {
        val cardView = binding.dialogCardShareLlCard
        if (cardView.width <= 0 || cardView.height <= 0) return null
        val bitmap = createBitmap(cardView.width, cardView.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        cardView.draw(canvas)
        return bitmap
    }

    private fun shareBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: run {
            bitmap.recycle()
            return
        }
        hostActivity.shareBitmapAsync(bitmap)
    }

    private fun saveBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: run {
            bitmap.recycle()
            return
        }
        PermissionHelper.requestStorage(hostActivity, object : PermissionHelper.PermissionCallback {
            override fun onGranted() {
                hostActivity.lifecycleScope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        try {
                            BitmapUtils.saveGallery(
                                bitmap,
                                "${BitmapUtils.FILE_NAME_PREFIX}${System.currentTimeMillis()}",
                            )
                        } finally {
                            if (!bitmap.isRecycled) {
                                bitmap.recycle()
                            }
                        }
                    }
                    ToastMaker.showShort(
                        hostActivity.getString(
                            if (saved) R.string.save_successful else R.string.save_failed,
                        ),
                    )
                }
            }

            override fun onDenied() {
                ToastMaker.showShort(hostActivity.getString(R.string.authorization_failed))
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        })
    }

    companion object {
        private const val TAG = "CardShareDialog"
        private const val ARG_LAYOUT_ID = "arg_layout_id"

        fun show(
            context: Context,
            @LayoutRes layoutId: Int,
            bindData: (View) -> Unit,
        ) {
            CardShareDialog().apply {
                arguments = Bundle().apply {
                    putInt(ARG_LAYOUT_ID, layoutId)
                }
                this.bindData = bindData
            }.showSafely(context, TAG)
        }
    }
}
