package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import androidx.core.graphics.scale
import androidx.fragment.app.FragmentManager
import com.github.chrisbanes.photoview.PhotoView
import per.goweii.codex.decoder.CodeDecoder
import per.goweii.codex.processor.zxing.ZXingMultiDecodeQRCodeProcessor
import per.goweii.wanandroid.base.BaseBindingBottomSheetDialogFragment
import per.goweii.wanandroid.ext.showSafely
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.permission.PermissionUtils
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.core.util.ext.gone
import per.goweii.wanandroid.core.util.ext.visible
import per.goweii.wanandroid.databinding.DialogImageMenuBinding
import per.goweii.wanandroid.utils.UrlOpenUtils
import kotlin.math.max

/**
 * 图片长按操作底部弹层（保存相册 / 识别二维码，基于 [BaseBindingBottomSheetDialogFragment]）。
 */
class ImageMenuDialog :
    BaseBindingBottomSheetDialogFragment<DialogImageMenuBinding>(DialogImageMenuBinding::inflate) {

    override val dimAmount: Float = 0.3f

    private var bitmap: Bitmap? = null
    private var qrcode: String? = null

    override fun initView(savedInstanceState: Bundle?) {
        val currentBitmap = bitmap
        if (currentBitmap == null) {
            dismissAllowingStateLoss()
            return
        }
        val qr = qrcode
        if (qr.isNullOrEmpty()) {
            binding.dialogImageMenuTvQrcode.gone()
        } else {
            binding.dialogImageMenuTvQrcode.visible()
            binding.dialogImageMenuTvQrcode.setOnClickListener {
                val hostContext = context
                dismissAllowingStateLoss()
                if (hostContext != null) {
                    UrlOpenUtils.with(qr).open(hostContext)
                }
            }
        }
        binding.dialogImageMenuTvSave.setOnClickListener {
            saveBitmap(currentBitmap)
            dismissAllowingStateLoss()
        }
        binding.dialogImageMenuIvDismiss.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    private fun saveBitmap(targetBitmap: Bitmap) {
        val hostContext = context ?: return
        PermissionUtils.requestStorage(hostContext, object : PermissionUtils.PermissionCallback {
            override fun onGranted() {
                if (BitmapUtils.saveGallery(targetBitmap, "wanandroid_article_image_${System.currentTimeMillis()}")) {
                    ToastMaker.showShort(hostContext.getString(R.string.save_successful))
                } else {
                    ToastMaker.showShort(hostContext.getString(R.string.save_failed))
                }
            }
        })
    }

    companion object {
        private const val TAG = "ImageMenuDialog"

        fun create(
            context: Context,
            iv: PhotoView,
            fragmentManager: FragmentManager? = null,
            onCreate: (ImageMenuDialog) -> Unit,
        ) {
            try {
                val bd = iv.drawable as? BitmapDrawable ?: return
                val bitmap = bd.bitmap ?: return
                val scale = max(720f / bitmap.width.toFloat(), 720f / bitmap.height.toFloat())
                val decodeBitmap = if (scale < 1f) {
                    bitmap.scale((bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), filter = false)
                } else {
                    bitmap
                }

                fun openDialog(qrText: String?) {
                    val dialog = ImageMenuDialog().apply {
                        this.bitmap = bitmap
                        this.qrcode = qrText
                    }
                    val shown = if (fragmentManager != null) {
                        dialog.showSafely(fragmentManager, TAG)
                    } else {
                        dialog.showSafely(context, TAG)
                    }
                    if (shown) {
                        onCreate(dialog)
                    }
                }

                CodeDecoder(ZXingMultiDecodeQRCodeProcessor()).decode(
                    decodeBitmap,
                    onSuccess = { results -> openDialog(results.firstOrNull()?.text) },
                    onFailure = { openDialog(null) },
                )
            } catch (_: Exception) {
            }
        }
    }
}
