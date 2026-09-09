package com.ryan.wanandroid.common.widget

import android.content.Context
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.View.OnFocusChangeListener
import android.view.View.OnTouchListener
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.ryan.wanandroid.R

/**
 * 带一键清空功能的输入框。
 *
 * 功能特性：
 * - 右侧显示清除图标（×），点击后清空输入内容
 * - 仅在输入框获焦且有内容时才显示清除图标
 * - 失去焦点后自动隐藏清除图标
 * - 继承 [RegexEditText]，可叠加正则过滤规则
 * - 兼容 RTL 布局：清除图标触摸区域自动镜像
 *
 * 注意：[setOnTouchListener] 和 [setOnFocusChangeListener] 已被代理，
 * 外部设置的监听器会在内部逻辑执行后正常回调，不会丢失。
 */
@Suppress("ClickableViewAccessibility")
class ClearEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = R.attr.editTextStyle
) : RegexEditText(context, attrs, defStyleAttr),
    OnTouchListener, OnFocusChangeListener, TextWatcher {
    
    /**
     * 右侧清除图标（×）。
     * 使用 [DrawableCompat.wrap] 包装以支持着色（tint）。
     */
    private val clearDrawable: Drawable =
        DrawableCompat.wrap(
            requireNotNull(ContextCompat.getDrawable(context, R.drawable.ic_edit_delete)) {
                "Missing drawable: ic_edit_delete"
            }
        )
    
    // 代理外部设置的监听器，保证内部逻辑与外部回调共存
    private var outerTouchListener: OnTouchListener? = null
    private var outerFocusChangeListener: OnFocusChangeListener? = null
    
    init {
        // 初始化图标绘制边界（必须调用，否则图标尺寸为 0）
        clearDrawable.setBounds(
            0, 0,
            clearDrawable.intrinsicWidth,
            clearDrawable.intrinsicHeight
        )
        
        // 初始状态：隐藏清除图标
        updateClearIcon(show = false)
        
        // 使用 super 注册内部监听器，防止被下方的代理方法拦截
        super.setOnTouchListener(this)
        super.setOnFocusChangeListener(this)
        super.addTextChangedListener(this)
        
        // 修复 RTL 布局下文字对齐异常（同 RegexEditText）
        if (textAlignment == TEXT_ALIGNMENT_GRAVITY) {
            textAlignment = TEXT_ALIGNMENT_VIEW_START
        }
    }
    
    // ----------------------------------------------------------------
    // 外部监听器代理
    // ----------------------------------------------------------------
    
    /**
     * 代理外部触摸监听器。
     * 非图标区域的触摸事件会在 [onTouch] 中转发给外部。
     */
    override fun setOnTouchListener(listener: OnTouchListener?) {
        outerTouchListener = listener
    }
    
    /**
     * 代理外部焦点监听器。
     * [onFocusChange] 内部逻辑执行完毕后转发给外部。
     */
    override fun setOnFocusChangeListener(listener: OnFocusChangeListener?) {
        outerFocusChangeListener = listener
    }
    
    // ----------------------------------------------------------------
    // 内部状态更新
    // ----------------------------------------------------------------
    
    /**
     * 控制右侧清除图标的显示/隐藏。
     *
     * 直接操作 [compoundDrawablesRelative] 的 end 位置（第三个）：
     * - [show] 为 true：放置 [clearDrawable]
     * - [show] 为 false：清除该位置（传 null）
     *
     * 不依赖 [Drawable.isVisible] 状态，避免状态不同步问题。
     */
    private fun updateClearIcon(show: Boolean) {
        val drawables = compoundDrawablesRelative
        setCompoundDrawablesRelative(
            drawables[0],                              // start
            drawables[1],                              // top
            if (show) clearDrawable else null,         // end（清除图标位置）
            drawables[3]                               // bottom
        )
    }
    
    // ----------------------------------------------------------------
    // OnFocusChangeListener 实现
    // ----------------------------------------------------------------
    
    /**
     * 焦点变化时同步清除图标可见性：
     * - 获焦且有内容 → 显示图标
     * - 失焦 → 隐藏图标
     */
    override fun onFocusChange(view: View, hasFocus: Boolean) {
        updateClearIcon(show = hasFocus && !text.isNullOrEmpty())
        outerFocusChangeListener?.onFocusChange(view, hasFocus)
    }
    
    // ----------------------------------------------------------------
    // OnTouchListener 实现
    // ----------------------------------------------------------------
    
    /**
     * 处理触摸事件，判断是否点击了右侧清除图标。
     *
     * 触摸区域判断（兼容 RTL）：
     * - LTR：图标位于右侧，x 在 [width - paddingEnd - iconWidth, width - paddingEnd] 范围内
     * - RTL：图标镜像至左侧，x 在 [paddingStart, paddingStart + iconWidth] 范围内
     *
     * 仅在 ACTION_UP 时响应清除，避免滑动误触。
     */
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        val touchX = event.x.toInt()
        val iconWidth = clearDrawable.intrinsicWidth
        val isRtl = resources.configuration.layoutDirection == LAYOUT_DIRECTION_RTL
        
        // 判断触摸点是否落在图标区域内
        val isTouchingIcon = if (isRtl) {
            touchX > paddingStart && touchX < paddingStart + iconWidth
        } else {
            touchX > width - iconWidth - paddingEnd && touchX < width - paddingEnd
        }
        
        if (clearDrawable.isVisible && isTouchingIcon) {
            if (event.action == MotionEvent.ACTION_UP) {
                // 清空输入内容（触发 onTextChanged → 图标自动隐藏）
                setText("")
            }
            // 消费触摸事件，不传递给外部
            return true
        }
        
        // 非图标区域，转发给外部触摸监听器
        return outerTouchListener?.onTouch(view, event) == true
    }
    
    // ----------------------------------------------------------------
    // TextWatcher 实现
    // ----------------------------------------------------------------
    
    /**
     * 文本变化时同步清除图标可见性：
     * 获焦状态下，有内容则显示图标，无内容则隐藏。
     */
    override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
        if (isFocused) {
            updateClearIcon(show = s.isNotEmpty())
        }
    }
    
    /** 无需处理，保留空实现 */
    override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
    
    /** 无需处理，保留空实现 */
    override fun afterTextChanged(s: Editable) = Unit
}