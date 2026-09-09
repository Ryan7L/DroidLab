package com.ryan.wanandroid.common.widget

import android.content.Context
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.View.OnFocusChangeListener
import android.view.View.OnTouchListener
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.ryan.wanandroid.common.widget.RegexEditText.Companion.REGEX_PASSWORD
import com.ryan.wanandroid.R

/**
 * 带密码显示/隐藏切换功能的输入框。
 *
 * 功能特性：
 * - 右侧显示眼睛图标，点击切换密码可见/不可见状态
 * - 仅在输入框获焦且有内容时才显示眼睛图标
 * - 失去焦点后自动隐藏眼睛图标
 * - 继承 [RegexEditText]，默认应用 [REGEX_PASSWORD] 过滤规则
 * - 兼容 RTL 布局：眼睛图标触摸区域自动镜像
 *
 * 注意：[setOnTouchListener] 和 [setOnFocusChangeListener] 已被代理，
 * 外部设置的监听器会在内部逻辑执行后正常回调，不会丢失。
 */
@Suppress("ClickableViewAccessibility")
class PasswordEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = R.attr.editTextStyle
) : RegexEditText(context, attrs, defStyleAttr),
    OnTouchListener, OnFocusChangeListener, TextWatcher {
    
    /**
     * 密码不可见时显示的图标（眼睛闭合），点击后切换为可见状态。
     * 名称含义：当前处于"隐藏密码"模式，图标提示"点我可显示"。
     */
    private val eyeClosedDrawable: Drawable =
        DrawableCompat.wrap(
            requireNotNull(ContextCompat.getDrawable(context, R.drawable.ic_eye_close)) {
                "Missing drawable: ic_eye_close"
            }
        )
    
    /**
     * 密码可见时显示的图标（眼睛睁开），点击后切换为隐藏状态。
     * 名称含义：当前处于"显示密码"模式，图标提示"点我可隐藏"。
     */
    private val eyeOpenDrawable: Drawable =
        DrawableCompat.wrap(
            requireNotNull(ContextCompat.getDrawable(context, R.drawable.ic_eye_open)) {
                "Missing drawable: ic_eye_open"
            }
        )
    
    /**
     * 当前右侧显示的图标引用，初始为 [eyeClosedDrawable]（密码默认不可见）。
     */
    private var currentDrawable: Drawable = eyeClosedDrawable
    
    /**
     * 是否处于密码可见模式。
     * 通过该标志驱动图标切换和 [transformationMethod] 变更。
     */
    private var isPasswordVisible: Boolean = false
    
    // 代理外部设置的监听器，避免覆盖内部注册的监听
    private var outerTouchListener: OnTouchListener? = null
    private var outerFocusChangeListener: OnFocusChangeListener? = null
    
    init {
        // 初始化两个图标的绘制边界（必须调用，否则图标尺寸为 0）
        eyeClosedDrawable.setBounds(
            0, 0,
            eyeClosedDrawable.intrinsicWidth,
            eyeClosedDrawable.intrinsicHeight
        )
        eyeOpenDrawable.setBounds(
            0, 0,
            eyeOpenDrawable.intrinsicWidth,
            eyeOpenDrawable.intrinsicHeight
        )
        
        // 若子类或 XML 未指定正则，则应用默认密码过滤规则
        if (getInputRegex() == null) {
            setInputRegex(REGEX_PASSWORD)
        }
        
        // 初始状态：图标隐藏，密码不可见
        updateEyeIcon(show = false)
        updatePasswordVisibility(visible = false)
        
        // 注册内部监听器（使用 super 防止被代理方法拦截）
        super.setOnTouchListener(this)
        super.setOnFocusChangeListener(this)
        super.addTextChangedListener(this)
        
        // 修复 RTL 布局下文字对齐异常（同 RegexEditText）
        if (textAlignment == TEXT_ALIGNMENT_GRAVITY) {
            textAlignment = TEXT_ALIGNMENT_VIEW_START
        }
    }
    
    // ----------------------------------------------------------------
    // 外部监听器代理（保证内部逻辑与外部回调共存）
    // ----------------------------------------------------------------
    
    /**
     * 代理外部的触摸监听器。
     * 内部已通过 [super.setOnTouchListener] 注册了自身，此处仅保存引用，
     * 在 [onTouch] 内非图标区域触摸时转发给外部。
     */
    override fun setOnTouchListener(onTouchListener: OnTouchListener?) {
        outerTouchListener = onTouchListener
    }
    
    /**
     * 代理外部的焦点变化监听器。
     * 内部已通过 [super.setOnFocusChangeListener] 注册了自身，此处仅保存引用，
     * 在 [onFocusChange] 内部逻辑执行完毕后转发给外部。
     */
    override fun setOnFocusChangeListener(onFocusChangeListener: OnFocusChangeListener?) {
        outerFocusChangeListener = onFocusChangeListener
    }
    
    // ----------------------------------------------------------------
    // 内部状态更新
    // ----------------------------------------------------------------
    
    /**
     * 控制右侧眼睛图标的显示/隐藏。
     *
     * 直接操作 [compoundDrawablesRelative] 的第三个位置（end 方向）：
     * - [show] 为 true：显示 [currentDrawable]
     * - [show] 为 false：清除该位置的图标（传 null）
     *
     * 不依赖 [Drawable.isVisible] 状态，逻辑更纯粹。
     */
    private fun updateEyeIcon(show: Boolean) {
        val drawables = compoundDrawablesRelative
        setCompoundDrawablesRelative(
            drawables[0],           // start
            drawables[1],           // top
            if (show) currentDrawable else null,  // end（眼睛图标位置）
            drawables[3]            // bottom
        )
    }
    
    /**
     * 切换密码可见/不可见状态，同步更新图标和输入框的 [transformationMethod]。
     *
     * @param visible true = 明文显示；false = 密文（小圆点）显示
     */
    private fun updatePasswordVisibility(visible: Boolean) {
        isPasswordVisible = visible
        currentDrawable = if (visible) eyeOpenDrawable else eyeClosedDrawable
        transformationMethod = if (visible) {
            HideReturnsTransformationMethod.getInstance()  // 明文
        } else {
            PasswordTransformationMethod.getInstance()     // 密文
        }
    }
    
    // ----------------------------------------------------------------
    // OnFocusChangeListener 实现
    // ----------------------------------------------------------------
    
    /**
     * 焦点变化时同步图标可见性：
     * - 获焦且有内容 → 显示图标
     * - 失焦 → 隐藏图标
     */
    override fun onFocusChange(view: View, hasFocus: Boolean) {
        updateEyeIcon(show = hasFocus && !text.isNullOrEmpty())
        outerFocusChangeListener?.onFocusChange(view, hasFocus)
    }
    
    // ----------------------------------------------------------------
    // OnTouchListener 实现
    // ----------------------------------------------------------------
    
    /**
     * 处理触摸事件，判断是否点击了右侧眼睛图标。
     *
     * 触摸区域判断逻辑（兼容 RTL）：
     * - LTR：图标位于右侧，触摸 x 在 [width - paddingEnd - iconWidth, width - paddingEnd] 范围内
     * - RTL：图标镜像至左侧，触摸 x 在 [paddingStart, paddingStart + iconWidth] 范围内
     *
     * 仅在 ACTION_UP 时响应切换，避免滑动误触。
     */
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        val touchX = event.x.toInt()
        val iconWidth = currentDrawable.intrinsicWidth
        val isRtl = resources.configuration.layoutDirection == LAYOUT_DIRECTION_RTL
        
        // 判断触摸点是否落在图标区域内
        val isTouchingIcon = if (isRtl) {
            touchX > paddingStart && touchX < paddingStart + iconWidth
        } else {
            touchX > width - iconWidth - paddingEnd && touchX < width - paddingEnd
        }
        
        if (currentDrawable.isVisible && isTouchingIcon) {
            if (event.action == MotionEvent.ACTION_UP) {
                // 切换密码可见状态（toggle）
                updatePasswordVisibility(visible = !isPasswordVisible)
                // 更新右侧图标为切换后的 currentDrawable
                updateEyeIcon(show = true)
                // 将光标移动到文本末尾，防止切换后光标位置异常
                text?.length?.let { setSelection(it) }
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
     * 文本变化时同步图标可见性：
     * 获焦状态下，有内容则显示图标，无内容则隐藏。
     */
    override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
        if (isFocused) {
            updateEyeIcon(show = s.isNotEmpty())
        }
    }
    
    /** 无需处理，保留空实现 */
    override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
    
    /** 无需处理，保留空实现 */
    override fun afterTextChanged(s: Editable) = Unit
}