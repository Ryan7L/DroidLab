package per.goweii.wanandroid.core.image

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.widget.ImageView
import androidx.core.graphics.drawable.toDrawable
import coil3.dispose
import coil3.imageLoader
import coil3.load
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.error
import coil3.request.placeholder
import coil3.request.transformations
import coil3.size.Precision
import coil3.toBitmap
import coil3.transform.RoundedCornersTransformation
import per.goweii.wanandroid.R

/**
 * 统一图片加载工具（基于 Coil 3，保持与原 `ImageLoader.java` 100% 相同的静态签名与占位/圆角/高斯模糊效果）。
 */
object ImageLoader {

    @JvmStatic
    fun image(imageView: ImageView, url: String?) {
        imageView.load(url) {
            placeholder(R.drawable.shape_image_place_holder)
            error(R.drawable.shape_image_place_holder)
        }
    }

    @JvmStatic
    fun raw(imageView: ImageView, url: String?) {
        imageView.load(url)
    }

    @JvmStatic
    fun roundImage(imageView: ImageView, url: String?, radius: Int) {
        imageView.load(url) {
            placeholder(R.drawable.shape_image_place_holder)
            error(R.drawable.shape_image_place_holder)
            allowHardware(false)
            if (radius > 0) {
                transformations(RoundedCornersTransformation(radius.toFloat()))
            }
        }
    }

    @JvmStatic
    fun gif(imageView: ImageView, url: String?) {
        imageView.load(url) {
            placeholder(R.drawable.shape_image_place_holder)
            error(R.drawable.shape_image_place_holder)
        }
    }

    @JvmStatic
    fun banner(imageView: ImageView, url: String?) {
        imageView.load(url) {
            placeholder(R.drawable.shape_image_place_holder)
            error(R.drawable.shape_image_place_holder)
        }
    }

    @JvmStatic
    fun userIcon(imageView: ImageView, url: String?) {
        imageView.load(url) {
            placeholder(R.drawable.shape_image_place_holder)
            error(R.drawable.shape_image_place_holder)
        }
    }

    @JvmStatic
    fun userIcon(imageView: ImageView, uri: Uri?) {
        imageView.load(uri) {
            placeholder(R.drawable.shape_image_place_holder)
            error(R.drawable.shape_image_place_holder)
        }
    }

    @JvmStatic
    fun userBlur(imageView: ImageView, url: String?) {
        if (url.isNullOrEmpty()) {
            imageView.dispose()
            imageView.setImageDrawable(Color.TRANSPARENT.toDrawable())
            return
        }
        imageView.load(url) {
            allowHardware(false)
            transformations(CoilBlurTransformation(0.2f))
        }
    }

    @JvmStatic
    fun userBlur(imageView: ImageView, uri: Uri?) {
        if (uri == null) {
            imageView.dispose()
            imageView.setImageDrawable(Color.TRANSPARENT.toDrawable())
            return
        }
        imageView.load(uri) {
            allowHardware(false)
            transformations(CoilBlurTransformation(0.2f))
        }
    }

    @JvmStatic
    fun userBlur(imageView: ImageView, res: Int) {
        imageView.load(res) {
            allowHardware(false)
            transformations(CoilBlurTransformation(0.2f))
        }
    }

    /**
     * 非 ImageView 场景的 Coil 3 软件位图加载（用于保存相册、通知栏封面、分享卡片绘制等）。
     * 默认强制 `allowHardware(false)`，调用方切勿手动对回调 [Bitmap] 调用 `recycle()`。
     */
    fun loadBitmap(
        context: Context,
        data: Any?,
        sizePx: Int? = null,
        allowHardware: Boolean = false,
        onSuccess: (Bitmap) -> Unit,
        onError: () -> Unit = {},
    ): Disposable? {
        if (data == null || (data is String && data.isBlank())) {
            onError()
            return null
        }
        val builder = ImageRequest.Builder(context)
            .data(data)
            .allowHardware(allowHardware)
            .target(
                onSuccess = { image -> onSuccess(image.toBitmap()) },
                onError = { onError() },
            )
        if (sizePx != null && sizePx > 0) {
            builder.size(sizePx, sizePx)
                .precision(Precision.EXACT)
        }
        return context.imageLoader.enqueue(builder.build())
    }
}
