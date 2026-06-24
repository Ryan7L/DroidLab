package com.ryan.devdroid.common.utils

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import androidx.annotation.*
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat

/**
 * 资源访问工具类，统一封装对 Drawable、String、Color、Dimen、Font 等系统资源的获取。
 *
 * ### Context 优先级策略
 * 优先使用当前 resumed Activity 的 Context（可正确解析 Theme 相关属性），
 * 若当前无前台 Activity（如后台服务场景），则回退到 Application Context。
 *
 * ### 依赖
 * 使用前须确保 [AppContextHolder] 已完成初始化（在 Application.onCreate() 中调用）。
 *
 * ### 使用示例
 * ```kotlin
 * val icon    = ResUtils.getDrawable(R.drawable.ic_logo)
 * val title   = ResUtils.getString(R.string.app_name)
 * val primary = ResUtils.getThemeColor(view, com.google.android.material.R.attr.colorPrimary)
 * val dp16    = ResUtils.dp2px(16f)
 * ```
 */
object ResUtils {
    
    // -------------------------------------------------------------------------
    // 内部 Context / Resources 获取
    // -------------------------------------------------------------------------
    
    /**
     * 当前最优 Context。
     * - 优先返回前台 Activity，以便 Theme 属性能被正确解析。
     * - 无前台 Activity 时返回 Application Context（无 Theme，慎用于 Theme 相关查询）。
     */
    private val context: Context
        get() = AppContextHolder.resumedActivity ?: AppContextHolder.applicationContext
    
    /** 当前 Context 对应的 [Resources] 实例。 */
    private val resources: Resources
        get() = context.resources
    
    // -------------------------------------------------------------------------
    // Drawable
    // -------------------------------------------------------------------------
    
    /**
     * 获取 Drawable 资源，已自动适配当前主题（API 21+ tint 支持）。
     *
     * @param resId Drawable 资源 ID（如 `R.drawable.ic_back`）
     * @return 对应的 [Drawable]，资源不存在时返回 null
     */
    fun getDrawable(@DrawableRes resId: Int): Drawable? =
        ContextCompat.getDrawable(context, resId)
    
    // -------------------------------------------------------------------------
    // String
    // -------------------------------------------------------------------------
    
    /**
     * 获取字符串资源。
     *
     * @param resId String 资源 ID（如 `R.string.app_name`）
     * @return 对应的字符串
     */
    fun getString(@StringRes resId: Int): String =
        resources.getString(resId)
    
    /**
     * 获取带格式化参数的字符串资源，等效于 [String.format]。
     *
     * 示例资源：`<string name="greeting">Hello, %s!</string>`
     * ```kotlin
     * ResUtils.getString(R.string.greeting, "Ryan") // → "Hello, Ryan!"
     * ```
     *
     * @param resId  String 资源 ID
     * @param formatArgs 格式化参数，与字符串中的占位符一一对应
     * @return 格式化后的字符串
     */
    fun getString(@StringRes resId: Int, vararg formatArgs: Any): String =
        resources.getString(resId, *formatArgs)
    
    /**
     * 获取字符串数组资源。
     *
     * @param resId String-array 资源 ID（如 `R.array.cities`）
     * @return 字符串数组
     */
    fun getStringArray(@ArrayRes resId: Int): Array<String> =
        resources.getStringArray(resId)
    
    // -------------------------------------------------------------------------
    // Color
    // -------------------------------------------------------------------------
    
    /**
     * 获取颜色资源值（ARGB 整数）。
     * 已适配 ColorStateList（取默认色），与 API 版本无关。
     *
     * @param resId Color 资源 ID（如 `R.color.primary`）
     * @return ARGB 颜色值
     */
    @ColorInt
    fun getColor(@ColorRes resId: Int): Int =
        ContextCompat.getColor(context, resId)
    
    /**
     * 获取 [ColorStateList] 资源，可用于按状态显示不同颜色的场景（如 selector）。
     *
     * @param resId Color 资源 ID
     * @return 对应的 [ColorStateList]，资源不存在时返回 null
     */
    fun getColorStateList(@ColorRes resId: Int): ColorStateList? =
        ContextCompat.getColorStateList(context, resId)
    
    // -------------------------------------------------------------------------
    // Theme Attribute Color
    // -------------------------------------------------------------------------
    
    /**
     * 从指定 Context 的当前主题中解析颜色属性值。
     *
     * 适用于获取 Material 主题色（如 `colorPrimary`、`colorSurface`）等 Theme Attribute。
     * 注意：Application Context 无主题，此方法应传入 Activity Context 或 View.context。
     *
     * @param context 携带目标主题的 Context（通常为 Activity）
     * @param attrResId Theme 属性 ID（如 `com.google.android.material.R.attr.colorPrimary`）
     * @return 解析得到的 ARGB 颜色值；属性未定义时返回 0（透明黑）
     */
    @ColorInt
    fun getThemeColor(context: Context, @AttrRes attrResId: Int): Int {
        val typedValue = TypedValue()
        // resolveAttribute 成功时 typedValue.data 即为颜色值
        return if (context.theme.resolveAttribute(attrResId, typedValue, true)) {
            typedValue.data
        } else {
            0
        }
    }
    
    /**
     * 从 View 所在的主题中解析颜色属性值，等同于 [getThemeColor(Context, Int)]。
     *
     * 在自定义 View 内部使用时更便捷，无需手动传 context。
     *
     * @param view      目标视图，其 context 携带所属 Activity 的主题
     * @param attrResId Theme 属性 ID
     * @return 解析得到的 ARGB 颜色值；属性未定义时返回 0
     */
    @ColorInt
    fun getThemeColor(view: View, @AttrRes attrResId: Int): Int =
        getThemeColor(view.context, attrResId)
    
    // -------------------------------------------------------------------------
    // Dimension
    // -------------------------------------------------------------------------
    
    /**
     * 获取 Dimen 资源的像素值（float，含小数精度）。
     * 适用于需要精确像素值的场景（如动画、自定义绘制）。
     *
     * @param resId Dimen 资源 ID（如 `R.dimen.card_elevation`）
     * @return 对应的像素值（px）
     */
    fun getDimen(@DimenRes resId: Int): Float =
        resources.getDimension(resId)
    
    /**
     * 获取 Dimen 资源的像素值（int，向下取整）。
     * 适用于 View 的 LayoutParams、padding 等需要整数像素的场景。
     *
     * @param resId Dimen 资源 ID
     * @return 对应的像素值（px），已取整
     */
    fun getDimenPx(@DimenRes resId: Int): Int =
        resources.getDimensionPixelSize(resId)
    
    /**
     * 将 dp 值转换为当前屏幕密度对应的 px 值（float）。
     *
     * @param dp 需要转换的 dp 值
     * @return 对应的 px 值
     */
    fun dp2px(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
    
    /**
     * 将 sp 值转换为当前屏幕密度对应的 px 值（float）。
     * 主要用于字体大小的手动计算。
     *
     * @param sp 需要转换的 sp 值
     * @return 对应的 px 值
     */
    fun sp2px(sp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
    
    // -------------------------------------------------------------------------
    // Integer / Boolean
    // -------------------------------------------------------------------------
    
    /**
     * 获取整数资源。
     *
     * @param resId Integer 资源 ID（如 `R.integer.max_retry`）
     * @return 对应的整数值
     */
    fun getInteger(@IntegerRes resId: Int): Int =
        resources.getInteger(resId)
    
    /**
     * 获取布尔资源。
     *
     * @param resId Bool 资源 ID（如 `R.bool.is_tablet`）
     * @return 对应的布尔值
     */
    fun getBoolean(@BoolRes resId: Int): Boolean =
        resources.getBoolean(resId)
    
    // -------------------------------------------------------------------------
    // Font
    // -------------------------------------------------------------------------
    
    /**
     * 获取字体资源（支持 XML 字体、OTF/TTF 字体文件）。
     * 内部使用 [ResourcesCompat] 以兼容 API 26 以下设备。
     *
     * @param resId Font 资源 ID（如 `R.font.roboto_medium`）
     * @return 对应的 [Typeface]，资源不存在时返回 null
     */
    fun getFont(@FontRes resId: Int): Typeface? =
        ResourcesCompat.getFont(context, resId)
}