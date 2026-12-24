package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.LayoutRes
import androidx.core.graphics.createBitmap
import per.goweii.wanandroid.base.BaseBindingDialogFragment
import per.goweii.wanandroid.ext.applySystemBarsPadding
import per.goweii.wanandroid.ext.showSafely
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.permission.PermissionUtils
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.ShareUtils
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.databinding.DialogCardShareBinding

/**
 * 卡片二维码分享全屏弹窗（[BaseBindingDialogFragment] + Edge-to-Edge 系统栏安全区避让）。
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
        binding.dialogCardShareLlAlbum.setOnClickListener(dismissListener)
        binding.dialogCardShareLlShare.setOnClickListener(dismissListener)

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

        val cardChild = LayoutInflater.from(requireContext())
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
        val bitmap = createBitmap(cardView.width, cardView.height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        cardView.draw(canvas)
        return bitmap
    }

    private fun shareBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: return
        ShareUtils.shareBitmap(hostActivity, bitmap)
    }

    private fun saveBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: return
        PermissionUtils.requestStorage(hostActivity, object : PermissionUtils.PermissionCallback {
            override fun onGranted() {
                if (BitmapUtils.saveGallery(bitmap, "wanandroid_app_${System.currentTimeMillis()}")) {
                    ToastMaker.showShort(hostActivity.getString(R.string.save_successful))
                } else {
                    ToastMaker.showShort(hostActivity.getString(R.string.save_failed))
                }
                bitmap.recycle()
            }

            override fun onDenied() {
                ToastMaker.showShort(hostActivity.getString(R.string.authorization_failed))
                bitmap.recycle()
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
