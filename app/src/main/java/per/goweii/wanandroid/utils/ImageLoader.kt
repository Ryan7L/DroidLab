package per.goweii.wanandroid.utils

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.widget.ImageView
import coil3.dispose
import coil3.load
import coil3.request.allowHardware
import coil3.request.error
import coil3.request.placeholder
import coil3.request.transformations
import coil3.transform.RoundedCornersTransformation
import per.goweii.wanandroid.image.CoilBlurTransformation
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
            imageView.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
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
            imageView.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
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
}
