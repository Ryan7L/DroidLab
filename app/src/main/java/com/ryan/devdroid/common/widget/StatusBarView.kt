package com.ryan.devdroid.common.widget

import android.content.Context
import android.util.AttributeSet
import android.view.View
import com.ryan.wanandroid.res.R
import per.goweii.statusbarcompat.StatusBarCompat

/**
 * 状态栏占位 View，用于在布局中撑起与状态栏等高的空间，
 * 同时支持控制状态栏图标颜色模式和透明度。
 *
 */
class StatusBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,   // XML 属性集，代码创建时为 null
    defStyleAttr: Int = 0          // 默认样式属性，通常传 0
) : View(context, attrs, defStyleAttr) {
    
    // -----------------------------------------------------------------------
    // 枚举定义
    // -----------------------------------------------------------------------
    
    /**
     * 状态栏背景透明度模式。
     * - UNCHANGED：不改变当前透明度状态
     * - TRANSPARENT：设置状态栏为透明
     * - UNTRANSPARENT：取消状态栏透明（恢复不透明）
     */
    enum class Transparent { UNCHANGED, TRANSPARENT, UNTRANSPARENT }
    
    /**
     * 状态栏图标（文字/图标）颜色模式。
     * - UNCHANGED：不改变当前图标颜色
     * - DARK_ICON：深色图标（适合浅色背景）
     * - LIGHT_ICON：浅色图标（适合深色背景）
     */
    enum class IconMode { UNCHANGED, DARK_ICON, LIGHT_ICON }
    
    // -----------------------------------------------------------------------
    // 属性定义（带自定义 setter，赋值时自动刷新状态栏）
    // -----------------------------------------------------------------------
    
    /**
     * 当前图标颜色模式。
     * 通过 setter 确保每次赋值后立即调用 [refreshIconMode] 生效。
     */
    var iconMode: IconMode = IconMode.UNCHANGED
        set(value) {
            field = value       // field 指向 backing field（即属性本身存储的值）
            refreshIconMode()   // 赋值后立即同步到状态栏
        }
    
    /**
     * 当前透明度模式。
     * 通过 setter 确保每次赋值后立即调用 [refreshTransparent] 生效。
     */
    var transparent: Transparent = Transparent.UNCHANGED
        set(value) {
            field = value
            refreshTransparent()
        }
    
    // -----------------------------------------------------------------------
    // 初始化块（从 XML 属性读取配置）
    // -----------------------------------------------------------------------
    
    init {
        // obtainStyledAttributes 获取自定义属性的 TypedArray
        // .use{} 是 Kotlin 扩展，块结束后自动调用 recycle()，防止内存泄漏
        context.obtainStyledAttributes(attrs, R.styleable.StatusBarView).use { typedArray ->
            
            // 读取 sbv_iconMode 属性（int），默认值 0 对应 IconMode.UNCHANGED
            // values() 返回枚举数组，通过下标映射到对应枚举值
            iconMode = IconMode.entries.toTypedArray()[
                typedArray.getInt(R.styleable.StatusBarView_sbv_iconMode, 0)
            ]
            
            // 读取 sbv_transparent 属性（int），默认值 0 对应 Transparent.UNCHANGED
            transparent = Transparent.entries.toTypedArray()[
                typedArray.getInt(R.styleable.StatusBarView_sbv_transparent, 0)
            ]
            // 注意：此处赋值会触发上方的自定义 setter，进而自动刷新状态栏
        }
    }
    
    // -----------------------------------------------------------------------
    // 状态栏控制方法
    // -----------------------------------------------------------------------
    
    /**
     * 根据当前 [iconMode] 刷新状态栏图标颜色。
     * 可在需要手动重新应用时调用（如 Activity 切换后）。
     */
    fun refreshIconMode() {
        when (iconMode) {
            IconMode.UNCHANGED  -> Unit                          // 不做任何操作，Unit 相当于 Java 的空 case
            IconMode.DARK_ICON  -> StatusBarCompat.setIconDark(context)   // 设置深色图标
            IconMode.LIGHT_ICON -> StatusBarCompat.setIconLight(context)  // 设置浅色图标
        }
    }
    
    /**
     * 根据当前 [transparent] 刷新状态栏透明度。
     * 可在需要手动重新应用时调用。
     */
    fun refreshTransparent() {
        when (transparent) {
            Transparent.UNCHANGED     -> Unit                              // 不做任何操作
            Transparent.TRANSPARENT   -> StatusBarCompat.transparent(context)    // 设置透明
            Transparent.UNTRANSPARENT -> StatusBarCompat.unTransparent(context)  // 取消透明
        }
    }
    
    // -----------------------------------------------------------------------
    // 测量逻辑
    // -----------------------------------------------------------------------
    
    /**
     * 重写测量方法，使 View 高度始终等于状态栏高度 + 上下 padding。
     * 宽度保持父容器传入的 MeasureSpec 尺寸不变。
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),          // 宽度：直接取 MeasureSpec 中的尺寸值
            statusBarHeight + paddingTop + paddingBottom    // 高度：状态栏高度 + 上下内边距
        )
    }
    
    /**
     * 获取系统状态栏高度（单位：px）。
     * 通过读取系统资源 "status_bar_height" 获得，若资源不存在则返回 0。
     *
     * 定义为计算属性（val），每次访问时实时计算，无需手动缓存。
     */
    val statusBarHeight: Int
        get() {
            // getIdentifier 动态查找系统资源 ID
            // "dimen" 表示资源类型，"android" 表示系统包名
            val resourceId = context.resources.getIdentifier(
                "status_bar_height", "dimen", "android"
            )
            // resourceId > 0 说明找到了对应资源，否则返回 0 作为兜底值
            return if (resourceId > 0) {
                context.resources.getDimensionPixelSize(resourceId)
            } else {
                0
            }
        }
}