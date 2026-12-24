package per.goweii.wanandroid.core.util.display

import android.annotation.SuppressLint
import android.content.Context
import android.util.DisplayMetrics
import per.goweii.wanandroid.core.util.Utils

/**
 * 显示相关帮助类（原 `DisplayInfoUtils.java` 的 Kotlin 化）：
 * 屏幕宽高/密度、导航栏检测、dp/px/sp 互转。保留 Java 调用兼容。
 */
@SuppressLint("StaticFieldLeak")
class DisplayInfoUtils private constructor() {

    private val context: Context = Utils.getAppContext()
    private val displayMetrics: DisplayMetrics = context.resources.displayMetrics

    /** 屏幕宽度像素。 */
    val widthPixels: Int get() = displayMetrics.widthPixels

    /** 屏幕高度像素。 */
    val heightPixels: Int get() = displayMetrics.heightPixels

    /** 屏幕像素密度（每英寸多少像素）。 */
    val densityDpi: Int get() = displayMetrics.densityDpi

    /** 屏幕密度（像素密度/160）。 */
    val density: Float get() = displayMetrics.density

    /** 字体缩放比例（一般和屏幕密度相等）。 */
    val scaledDensity: Float
        @Suppress("DEPRECATION") get() = displayMetrics.scaledDensity

    /** X 方向的像素密度。 */
    val xdpi: Float get() = displayMetrics.xdpi

    /** Y 方向的像素密度。 */
    val ydpi: Float get() = displayMetrics.ydpi

    /** 检测是否有虚拟导航栏。 */
    fun hasNavigationBar(): Boolean {
        var hasNavigationBar = false
        val rs = context.resources
        val id = rs.getIdentifier("config_showNavigationBar", "bool", "android")
        if (id > 0) {
            hasNavigationBar = rs.getBoolean(id)
        }
        try {
            val systemPropertiesClass = Class.forName("android.os.SystemProperties")
            val m = systemPropertiesClass.getMethod("get", String::class.java)
            val navBarOverride = m.invoke(systemPropertiesClass, "qemu.hw.mainkeys") as String?
            if ("1" == navBarOverride) {
                hasNavigationBar = false
            } else if ("0" == navBarOverride) {
                hasNavigationBar = true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return hasNavigationBar
    }

    /** 获取导航栏高度。 */
    val navigationBarHeight: Int
        get() {
            val rid = context.resources.getIdentifier("config_showNavigationBar", "bool", "android")
            if (rid != 0) {
                val resourceId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
                if (resourceId > 0) {
                    return context.resources.getDimensionPixelSize(resourceId)
                }
            }
            return 0
        }

    fun dp2px(dp: Float): Float = dp * density

    fun px2dp(px: Float): Float = px / density

    fun sp2px(sp: Float): Float = sp * scaledDensity

    fun px2sp(px: Float): Float = px / scaledDensity

    fun dp2sp(dp: Float): Float = dp * density / scaledDensity

    fun sp2dp(sp: Float): Float = sp * scaledDensity / density

    companion object {
        private val INSTANCE = DisplayInfoUtils()

        @JvmStatic
        fun getInstance(): DisplayInfoUtils = INSTANCE
    }
}
