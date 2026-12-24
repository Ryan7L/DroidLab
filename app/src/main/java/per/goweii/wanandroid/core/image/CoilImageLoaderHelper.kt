package per.goweii.wanandroid.core.image

import android.content.Context
import android.graphics.Bitmap
import coil3.imageLoader
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap

/**
 * 非 ImageView 场景的 Coil 3 软件位图加载辅助工具（用于保存相册、通知栏封面、分享卡片绘制等）。
 *
 * 默认强制 `allowHardware(false)`，避免软件 Canvas / `Bitmap.compress` / `RemoteViews` Binder 传输触发硬件位图崩溃；
 * 调用方切勿对回调的 [Bitmap] 手动调用 `recycle()`（由 Coil 内存缓存统一管理）。
 */
object CoilImageLoaderHelper {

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
                onSuccess = { image ->
                    onSuccess(image.toBitmap())
                },
                onError = {
                    onError()
                },
            )
        if (sizePx != null && sizePx > 0) {
            builder.size(sizePx, sizePx)
                .precision(Precision.EXACT)
        }
        return context.imageLoader.enqueue(builder.build())
    }
}
