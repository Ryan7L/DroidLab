package per.goweii.wanandroid.core.util

import android.content.Context
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.view.View
import androidx.annotation.ArrayRes
import androidx.annotation.BoolRes
import androidx.annotation.ColorRes
import androidx.annotation.DimenRes
import androidx.annotation.DrawableRes
import androidx.annotation.IntegerRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader

/**
 * 资源读取工具（原 `ResUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object ResUtils {
    @JvmStatic
    fun getContext(): Context = Utils.getResumedActivity() ?: Utils.getAppContext()

    @JvmStatic
    fun getResources(): Resources = getContext().resources

    @JvmStatic
    fun getDrawable(@DrawableRes id: Int): Drawable? = ContextCompat.getDrawable(getContext(), id)

    @JvmStatic
    fun getString(@StringRes id: Int): String = getResources().getString(id)

    @Deprecated("Use getColor(Context, int) or ContextCompat.getColor")
    @JvmStatic
    fun getColor(@ColorRes id: Int): Int = ContextCompat.getColor(getContext(), id)

    @JvmStatic
    fun getColor(context: Context, @ColorRes id: Int): Int = ContextCompat.getColor(context, id)

    @JvmStatic
    fun getColor(view: View, @ColorRes id: Int): Int = ContextCompat.getColor(view.context, id)

    @JvmStatic
    fun getDimens(@DimenRes id: Int): Float = getResources().getDimension(id)

    @JvmStatic
    fun getStringArray(@ArrayRes id: Int): Array<String> = getResources().getStringArray(id)

    @JvmStatic
    fun getBoolean(@BoolRes id: Int): Boolean = getResources().getBoolean(id)

    @JvmStatic
    fun getInteger(@IntegerRes id: Int): Int = getResources().getInteger(id)

    @JvmStatic
    fun getAssets(fileName: String): String {
        val stringBuilder = StringBuilder()
        try {
            val assetManager = Utils.getAppContext().assets
            val bf = BufferedReader(InputStreamReader(assetManager.open(fileName)))
            var line: String? = bf.readLine()
            while (line != null) {
                stringBuilder.append(line)
                line = bf.readLine()
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
        return stringBuilder.toString()
    }
}
