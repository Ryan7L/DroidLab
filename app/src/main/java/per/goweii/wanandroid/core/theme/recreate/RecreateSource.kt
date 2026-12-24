package per.goweii.wanandroid.core.theme.recreate

import android.graphics.Bitmap

internal data class RecreateSource(
    val bitmap: Bitmap,
    val action: Runnable,
) {
    fun recycle() {
        bitmap.recycle()
    }
}