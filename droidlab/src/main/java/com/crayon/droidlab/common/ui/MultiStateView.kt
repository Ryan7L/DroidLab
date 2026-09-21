package com.crayon.droidlab.common.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.IntDef
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import androidx.core.content.withStyledAttributes
import androidx.core.view.isVisible
import com.crayon.droidlab.R
import com.crayon.droidlab.common.ui.MultiStateView.Companion.VIEW_STATE_CONTENT
import com.crayon.droidlab.common.ui.MultiStateView.Companion.VIEW_STATE_EMPTY
import com.crayon.droidlab.common.ui.MultiStateView.Companion.VIEW_STATE_ERROR
import com.crayon.droidlab.common.ui.MultiStateView.Companion.VIEW_STATE_LOADING
import com.crayon.droidlab.common.ui.MultiStateView.Companion.VIEW_STATE_UNKNOWN

/**
 * 多状态视图容器，在四种状态间切换显示内容：
 *
 * - [VIEW_STATE_CONTENT] — 正常内容（XML 中直接嵌套的第一个非状态子 View）
 * - [VIEW_STATE_LOADING] — 加载中
 * - [VIEW_STATE_ERROR] — 错误
 * - [VIEW_STATE_EMPTY] — 空数据
 *
 * 每种状态对应一个独立的布局 View，同一时刻只有一个可见。
 * content view 由 XML 布局中的子 View 自动识别（第一个非 loading/empty/error 的 View），
 * 其余三种状态通过 XML 属性指定布局，未指定时使用默认的 `layout_state_xxx_center`。
 *
 * ## XML 用法
 * ```xml
 * <com.crayon.droidlab.common.ui.MultiStateView
 *     android:layout_width="match_parent"
 *     android:layout_height="match_parent"
 *     app:msv_viewState="content"
 *     app:msv_loadingView="@layout/custom_loading"
 *     app:msv_animateViewChanges="true">
 *
 *     <!-- content view：第一个子 View 自动识别 -->
 *     <RecyclerView ... />
 * </com.crayon.droidlab.common.ui.MultiStateView>
 * ```
 *
 * ## 代码用法
 * ```kotlin
 * msv.toLoading()                          // 切换到加载态
 * msv.toError(iconRes = R.drawable.ic_net)  // 切换到错误态，自定义图标
 * msv.toEmpty()                             // 切换到空态
 * msv.toContent()                           // 切回内容态
 *
 * msv.setErrorAndEmptyClickListener { retry() }  // 错误/空态点击重试
 * ```
 *
 * @param context
 * @param attrs   XML 属性（可选）
 * @param defStyleAttr 默认样式（可选）
 */
class MultiStateView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    
    /** 视图状态约束注解，配合 Lint 在编译期校验传入的状态值合法。 */
    @IntDef(
        VIEW_STATE_UNKNOWN,
        VIEW_STATE_CONTENT,
        VIEW_STATE_ERROR,
        VIEW_STATE_EMPTY,
        VIEW_STATE_LOADING
    )
    @Retention(AnnotationRetention.SOURCE)
    annotation class ViewState
    
    companion object {
        /** 初始未知状态，仅在 [onAttachedToWindow] 前出现 */
        const val VIEW_STATE_UNKNOWN = -1
        
        /** 正常内容态 */
        const val VIEW_STATE_CONTENT = 0
        
        /** 错误态 */
        const val VIEW_STATE_ERROR = 1
        
        /** 空数据态 */
        const val VIEW_STATE_EMPTY = 2
        
        /** 加载中态 */
        const val VIEW_STATE_LOADING = 3
    }
    
    /** 状态变化监听器。使用 [fun interface] 支持 SAM 转换，调用方可用 lambda 简写。 */
    fun interface StateListener {
        /** 状态发生变化时回调 */
        fun onStateChanged(@ViewState viewState: Int)
    }
    
    private val inflater = LayoutInflater.from(context)
    
    private var contentView: View? = null
    private var loadingView: View? = null
    private var errorView: View? = null
    private var emptyView: View? = null
    
    private var animateViewChanges = false
    private var stateListener: StateListener? = null
    
    /**
     * 当前视图状态。
     *
     * 设置相同值不会触发任何操作（幂等）。
     * 切换时自动隐藏旧状态 View、显示新状态 View，并通知 [stateListener]。
     */
    @ViewState
    var viewState = VIEW_STATE_UNKNOWN
        set(value) {
            if (value != field) {
                val previous = field
                field = value
                applyViewVisibility(previous)
                stateListener?.onStateChanged(field)
            }
        }
    
    init {
        attrs?.let { initFromAttrs(it) }
    }
    
    /**
     * 从 XML 属性初始化三种状态 View。
     *
     * 未通过 XML 指定的 View 使用默认布局：`layout_state_loading_center`、
     * `layout_state_empty_center`、`layout_state_error_center`。
     */
    private fun initFromAttrs(attrs: AttributeSet) {
        context.withStyledAttributes(attrs, R.styleable.MultiStateView) {
            val loadingResId = getResourceId(
                R.styleable.MultiStateView_msv_loadingView,
                R.layout.layout_state_loading_center
            )
            loadingView = inflater.inflate(loadingResId, this@MultiStateView, false)
            addView(loadingView)
            
            val emptyResId = getResourceId(
                R.styleable.MultiStateView_msv_emptyView,
                R.layout.layout_state_empty_center
            )
            emptyView = inflater.inflate(emptyResId, this@MultiStateView, false)
            addView(emptyView)
            
            val errorResId = getResourceId(
                R.styleable.MultiStateView_msv_errorView,
                R.layout.layout_state_error_center
            )
            errorView = inflater.inflate(errorResId, this@MultiStateView, false)
            addView(errorView)
            
            viewState = getInt(R.styleable.MultiStateView_msv_viewState, VIEW_STATE_CONTENT)
            animateViewChanges =
                getBoolean(R.styleable.MultiStateView_msv_animateViewChanges, false)
        }
    }
    
    /**
     * View 附加到 Window 时确保 contentView 已存在，并触发首次可见性设置。
     * 此处用 [VIEW_STATE_UNKNOWN] 作为 previousState，表示初始渲染。
     */
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requireNotNull(contentView) { "Content view is not defined" }
        applyViewVisibility(VIEW_STATE_UNKNOWN)
    }
    
    /**
     * 拦截所有 addView 调用，识别 content view。
     *
     * XML 中直接嵌套的第一个非状态子 View 会被自动识别为 contentView，
     * 通过判断它不是 loading/empty/error view 来确定。
     * 重写全部 addView / addViewInLayout 变体确保所有添加路径都被覆盖。
     */
    // ── addView 拦截：识别 contentView ──────────────────────────────────
    
    override fun addView(child: View?) {
        child?.let { if (it.isValidContentView()) contentView = it }
        super.addView(child)
    }
    
    override fun addView(child: View?, index: Int) {
        child?.let { if (it.isValidContentView()) contentView = it }
        super.addView(child, index)
    }
    
    override fun addView(child: View?, index: Int, params: ViewGroup.LayoutParams?) {
        child?.let { if (it.isValidContentView()) contentView = it }
        super.addView(child, index, params)
    }
    
    override fun addView(child: View?, params: ViewGroup.LayoutParams?) {
        child?.let { if (it.isValidContentView()) contentView = it }
        super.addView(child, params)
    }
    
    override fun addView(child: View?, width: Int, height: Int) {
        child?.let { if (it.isValidContentView()) contentView = it }
        super.addView(child, width, height)
    }
    
    override fun addViewInLayout(
        child: View?,
        index: Int,
        params: ViewGroup.LayoutParams?
    ): Boolean {
        child?.let { if (it.isValidContentView()) contentView = it }
        return super.addViewInLayout(child, index, params)
    }
    
    override fun addViewInLayout(
        child: View?, index: Int, params: ViewGroup.LayoutParams?, preventRequestLayout: Boolean
    ): Boolean {
        child?.let { if (it.isValidContentView()) contentView = it }
        return super.addViewInLayout(child, index, params, preventRequestLayout)
    }
    
    // ── 公开 API ────────────────────────────────────────────────────────
    
    /** 获取指定状态对应的 View，[VIEW_STATE_UNKNOWN] 返回 null */
    fun getView(@ViewState state: Int): View? = when (state) {
        VIEW_STATE_CONTENT -> contentView
        VIEW_STATE_ERROR -> errorView
        VIEW_STATE_EMPTY -> emptyView
        VIEW_STATE_LOADING -> loadingView
        else -> null
    }
    
    /**
     * 运行时替换某个状态的 View。
     *
     * @param view           替换后的 View
     * @param state          要替换的状态
     * @param switchToState  替换后是否立即切换到该状态，默认 false
     */
    fun setViewForState(view: View, @ViewState state: Int, switchToState: Boolean = false) {
        when (state) {
            VIEW_STATE_CONTENT -> {
                contentView?.let { removeView(it) }
                contentView = view
                addView(view)
            }
            
            VIEW_STATE_ERROR -> {
                errorView?.let { removeView(it) }
                errorView = view
                addView(view)
            }
            
            VIEW_STATE_EMPTY -> {
                emptyView?.let { removeView(it) }
                emptyView = view
                addView(view)
            }
            
            VIEW_STATE_LOADING -> {
                loadingView?.let { removeView(it) }
                loadingView = view
                addView(view)
            }
            
            VIEW_STATE_UNKNOWN -> {
            }
        }
        applyViewVisibility(VIEW_STATE_UNKNOWN)
        if (switchToState) viewState = state
    }
    
    /**
     * 运行时通过布局资源替换某个状态的 View。
     *
     * @param layoutRes      布局资源 ID
     * @param state          要替换的状态
     * @param switchToState  替换后是否立即切换到该状态，默认 false
     */
    fun setViewForState(
        @LayoutRes layoutRes: Int,
        @ViewState state: Int,
        switchToState: Boolean = false
    ) {
        val view = inflater.inflate(layoutRes, this, false)
        setViewForState(view, state, switchToState)
    }
    
    /** 设置状态切换时是否启用淡入淡出动画，默认 false */
    fun setAnimateLayoutChanges(animate: Boolean) {
        animateViewChanges = animate
    }
    
    /** 设置状态变化监听器，传 null 取消监听 */
    fun setStateListener(listener: StateListener?) {
        stateListener = listener
    }
    
    // ── 便捷状态切换 ─────────────────────────────────────────────────────
    
    /** 切换到内容态 */
    fun toContent() {
        viewState = VIEW_STATE_CONTENT
    }
    
    /** 切换到加载中态 */
    fun toLoading() {
        viewState = VIEW_STATE_LOADING
    }
    
    /**
     * 切换到错误态，并配置错误视图的图标和文案。
     *
     * @param force   true 时无论当前状态都强制切换；
     *                false 时仅在非内容态下才切换，避免打断正常内容展示
     * @param iconRes 错误图标资源，null 隐藏图标
     * @param textRes 错误文案资源，null 隐藏文案
     */
    fun toError(
        force: Boolean = false,
        @DrawableRes iconRes: Int? = R.drawable.ic_error,
        @StringRes textRes: Int? = null
    ) {
        if (force || viewState != VIEW_STATE_CONTENT) {
            viewState = VIEW_STATE_ERROR
        }
        
        val errorView = getView(VIEW_STATE_ERROR) ?: return
        
        errorView.findViewById<ImageView>(R.id.iv_error)?.apply {
            if (iconRes == null) isVisible = false
            else {
                setImageResource(iconRes); isVisible = true
            }
        }
        errorView.findViewById<TextView>(R.id.tv_error)?.apply {
            if (textRes == null) isVisible = false
            else {
                setText(textRes); isVisible = true
            }
        }
    }
    
    /**
     * 切换到空数据态，并配置空态视图的图标和文案。
     *
     * @param force   true 时无论当前状态都强制切换；
     *                false 时仅在非内容态下才切换
     * @param iconRes 空态图标资源，null 隐藏图标
     * @param textRes 空态文案资源，null 隐藏文案
     */
    fun toEmpty(
        force: Boolean = false,
        @DrawableRes iconRes: Int? = R.drawable.ic_empty,
        @StringRes textRes: Int? = null
    ) {
        if (force || viewState != VIEW_STATE_CONTENT) {
            viewState = VIEW_STATE_EMPTY
        }
        
        val emptyView = getView(VIEW_STATE_EMPTY) ?: return
        
        emptyView.findViewById<ImageView>(R.id.iv_empty)?.apply {
            if (iconRes == null) isVisible = false
            else {
                setImageResource(iconRes); isVisible = true
            }
        }
        emptyView.findViewById<TextView>(R.id.tv_empty)?.apply {
            if (textRes == null) isVisible = false
            else {
                setText(textRes); isVisible = true
            }
        }
    }
    
    /** 为错误态视图设置点击监听（通常用于"点击重试"） */
    fun setErrorClickListener(listener: () -> Unit) {
        getView(VIEW_STATE_ERROR)?.setOnClickListener { listener() }
    }
    
    /** 为空态视图设置点击监听 */
    fun setEmptyClickListener(listener: () -> Unit) {
        getView(VIEW_STATE_EMPTY)?.setOnClickListener { listener() }
    }
    
    /** 同时为错误态和空态视图设置点击监听（简化重试场景的调用） */
    fun setErrorAndEmptyClickListener(listener: () -> Unit) {
        setErrorClickListener(listener)
        setEmptyClickListener(listener)
    }
    
    /**
     * 核心可见性切换逻辑。
     *
     * 1. 始终显式隐藏所有非目标 View（与 Java 原版一致）
     * 2. 非动画路径：直接显示目标 View
     * 3. 动画路径：淡出前身 View → 隐藏 → 显示目标 View → 淡入
     */
    private fun applyViewVisibility(previousState: Int) {
        val targetView =
            getView(viewState) ?: throw NullPointerException("View for state $viewState is null")
        
        // 与 Java 原版一致：始终显式隐藏所有非目标 View
        if (viewState != VIEW_STATE_LOADING) loadingView?.visibility = GONE
        if (viewState != VIEW_STATE_ERROR) errorView?.visibility = GONE
        if (viewState != VIEW_STATE_EMPTY) emptyView?.visibility = GONE
        if (viewState != VIEW_STATE_CONTENT) contentView?.visibility = GONE
        
        if (animateViewChanges) {
            // 动画路径：targetView 的显隐由动画控制，此处不设 VISIBLE
            animateLayoutChange(getView(previousState), targetView)
        } else {
            targetView.visibility = VISIBLE
        }
    }
    
    /**
     * 淡入淡出动画：先淡出 previousView（250ms），完成后再淡入 targetView（250ms）。
     * 前身 View 为 null 时直接显示目标，无动画。
     */
    private fun animateLayoutChange(previousView: View?, targetView: View) {
        if (previousView == null) {
            targetView.visibility = VISIBLE
            return
        }
        
        previousView.visibility = VISIBLE
        ObjectAnimator.ofFloat(previousView, "alpha", 1f, 0f).apply {
            duration = 250
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    previousView.visibility = GONE
                    targetView.visibility = VISIBLE
                    ObjectAnimator.ofFloat(targetView, "alpha", 0f, 1f).apply {
                        duration = 250
                        start()
                    }
                }
            })
            start()
        }
    }
    
    /**
     * 判断是否为合法的 content view：
     * - 尚未有 contentView，或就是已有的 contentView 本身（重复 addView 场景）
     * - 不能是 loading/empty/error 中的任何一个
     */
    private fun View.isValidContentView(): Boolean {
        if (contentView != null && contentView !== this) return false
        return this !== loadingView && this !== errorView && this !== emptyView
    }
}
