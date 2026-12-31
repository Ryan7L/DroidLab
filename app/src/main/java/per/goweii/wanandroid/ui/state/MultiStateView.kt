package per.goweii.wanandroid.ui.state

import android.content.Context
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.LayoutRes
import androidx.annotation.MainThread
import androidx.core.content.withStyledAttributes
import androidx.core.os.BundleCompat
import androidx.core.view.isEmpty
import androidx.transition.Fade
import androidx.transition.Transition
import androidx.transition.TransitionManager
import com.google.android.material.transition.MaterialFade
import com.google.android.material.transition.MaterialFadeThrough
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * 在内容、加载、空数据和错误布局之间切换的容器。
 *
 * 只允许直接添加一个内容 View，其他状态通过 XML 属性或 [setViewForState] 注册。
 * 移除当前视图后，依次选择可用的内容、加载、空数据、错误视图。
 * 行为参考 Kennyc1012/MultiStateView（Apache-2.0）。
 */
@MainThread
class MultiStateView(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    constructor(context: Context) : this(context, null)
    
    /** 容器支持切换的四个互斥视图状态。 */
    enum class ViewState { CONTENT, ERROR, EMPTY, LOADING }
    
    /** 状态切换效果：无动画、淡入淡出、先淡出再淡入、缩放淡入。 */
    enum class StateAnimation { NONE, FADE, FADE_THROUGH, SCALE_FADE }
    
    private val motion by lazy { UiMotion(context) }
    private val stateViews = mutableMapOf<ViewState, View>()
    private var currentState = ViewState.CONTENT
    
    /** 默认切换效果。首次布局、状态恢复和移除后的回退不播放动画。 */
    var stateAnimation: StateAnimation = StateAnimation.NONE
    
    /** 动画时长，单位为毫秒。设为 0 时直接切换。 */
    var animationDuration: Long =
        resources.getInteger(R.integer.motion_duration_state_change).toLong()
        set(value) {
            require(value >= 0) { "动画时长不能为负数" }
            field = value
        }
    
    /** 保留原有开关，未指定效果时开启使用淡入淡出。 */
    var animateViewChanges: Boolean
        get() = stateAnimation != StateAnimation.NONE
        set(value) {
            if (value == animateViewChanges) return
            stateAnimation = if (value) StateAnimation.FADE else StateAnimation.NONE
        }
    
    /** 仅在状态实际改变时回调，新状态视图已更新。 */
    var onStateChanged: ((ViewState) -> Unit)? = null
    
    /** 当前显示状态。切换前需注册目标状态对应的 View。 */
    var viewState: ViewState
        get() = currentState
        set(value) = showState(value)
    
    init {
        context.withStyledAttributes(attrs, R.styleable.MultiStateView) {
            currentState = when (getInt(R.styleable.MultiStateView_msv_viewState, 0)) {
                1 -> ViewState.ERROR
                2 -> ViewState.EMPTY
                3 -> ViewState.LOADING
                else -> ViewState.CONTENT
            }
            stateAnimation = when (getInt(R.styleable.MultiStateView_msv_animation, -1)) {
                0 -> StateAnimation.NONE
                1 -> StateAnimation.FADE
                2 -> StateAnimation.FADE_THROUGH
                3 -> StateAnimation.SCALE_FADE
                else -> if (getBoolean(R.styleable.MultiStateView_msv_animateViewChanges, false)) {
                    StateAnimation.FADE
                } else {
                    StateAnimation.NONE
                }
            }
            animationDuration = getInt(
                R.styleable.MultiStateView_msv_animationDuration,
                animationDuration.toInt(),
            ).toLong()
            inflateStateView(
                ViewState.LOADING,
                getResourceId(R.styleable.MultiStateView_msv_loadingView, 0)
            )
            inflateStateView(
                ViewState.EMPTY,
                getResourceId(R.styleable.MultiStateView_msv_emptyView, 0)
            )
            inflateStateView(
                ViewState.ERROR,
                getResourceId(R.styleable.MultiStateView_msv_errorView, 0)
            )
        }
    }
    
    /** 获取已注册的状态视图。 */
    fun getView(state: ViewState): View? = stateViews[state]
    
    /** 替换状态视图，可在注册后立即切换到该状态。 */
    fun setViewForState(state: ViewState, view: View, switchToState: Boolean = false) {
        val previousView = stateViews[state]
        if (previousView !== view) {
            require(view.parent == null || view.parent === this) {
                "The state view already belongs to another parent"
            }
            require(stateViews.none { (key, registered) -> key != state && registered === view }) {
                "A view can only represent one state"
            }
            if (previousView != null) TransitionManager.endTransitions(this)
            stateViews[state] = view
            previousView?.let(::removeView)
            if (view.parent == null) addView(view)
            updateChildrenVisibility()
        }
        if (switchToState) viewState = state
    }
    
    /** 使用 XML 布局替换状态视图，保留布局声明的 LayoutParams。 */
    fun setViewForState(
        state: ViewState,
        @LayoutRes layout: Int,
        switchToState: Boolean = false,
    ) {
        val view = LayoutInflater.from(context).inflate(layout, this, false)
        setViewForState(state, view, switchToState)
    }
    
    override fun addView(child: View, index: Int, params: ViewGroup.LayoutParams?) {
        // 在父容器接管子 View 前校验，避免多余的 XML 子节点被静默隐藏。
        require(ViewState.CONTENT !in stateViews || stateViews.values.any { it === child }) {
            "MultiStateView 只能有一个内容视图，请用布局包裹多个子视图，或用 setViewForState 注册其他状态"
        }
        super.addView(child, index, params)
    }
    
    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        if (stateViews.values.none { it === child } && ViewState.CONTENT !in stateViews) {
            stateViews[ViewState.CONTENT] = child
        }
        child.visibility = if (getView(currentState) === child) VISIBLE else GONE
    }
    
    override fun onViewRemoved(child: View) {
        super.onViewRemoved(child)
        // 替换视图时映射已指向新实例，移除旧实例无需切换状态。
        val removedState = stateViews.entries.firstOrNull { it.value === child }?.key ?: return
        stateViews.remove(removedState)
        if (removedState != currentState) return
        
        // removeAllViews 会先清零 childCount，再逐个通知移除，不能回调即将消失的状态。
        if (isEmpty()) {
            currentState = ViewState.CONTENT
            return
        }
        val fallbackState = when {
            ViewState.CONTENT in stateViews -> ViewState.CONTENT
            ViewState.LOADING in stateViews -> ViewState.LOADING
            ViewState.EMPTY in stateViews -> ViewState.EMPTY
            ViewState.ERROR in stateViews -> ViewState.ERROR
            else -> return
        }
        showState(fallbackState, StateAnimation.NONE)
    }
    
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!isInEditMode) {
            // 内容视图可能已被动态移除，重新挂载时仍可显示有效的回退状态。
            checkNotNull(getView(currentState)) { "MultiStateView 未注册当前状态的视图：$currentState" }
        }
    }
    
    override fun onSaveInstanceState(): Parcelable {
        val superState = super.onSaveInstanceState()
        return Bundle().apply {
            putParcelable(KEY_SUPER_STATE, superState)
            putString(KEY_VIEW_STATE, currentState.name)
        }
    }
    
    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is Bundle) {
            super.onRestoreInstanceState(state)
            return
        }
        val superState = BundleCompat.getParcelable(state, KEY_SUPER_STATE, Parcelable::class.java)
        super.onRestoreInstanceState(superState)
        val savedStateName = state.getString(KEY_VIEW_STATE)
        val restoredState = ViewState.entries.firstOrNull { it.name == savedStateName }
        // 动态注册的布局可能尚未重建，此时保留 XML 或调用方配置的状态。
        if (restoredState != null && getView(restoredState) != null) {
            showState(restoredState, StateAnimation.NONE)
        }
    }
    
    /** [animation] 只覆盖本次过渡，不修改控件的默认效果。回调发生在渲染后，无需等待动画结束。 */
    fun showState(state: ViewState, animation: StateAnimation = stateAnimation) {
        val targetView = checkNotNull(getView(state)) { "MultiStateView 未注册状态视图：$state" }
        if (currentState == state) return
        if (isAttachedToWindow && isLaidOut) {
            // 即使本次不播放动画，也要先结束前一次过渡，防止旧视图短暂重现。
            TransitionManager.endTransitions(this)
            if (animation != StateAnimation.NONE && animationDuration > 0 && isShown && motion.enabled) {
                createTransition(animation)?.let { transition ->
                    // 只捕获切换的两个根视图，避免遍历 RecyclerView 的列表项。
                    getView(currentState)?.let { transition.addTarget(it) }
                    transition.addTarget(targetView)
                    if (animation == StateAnimation.FADE) transition.interpolator = motion.standard
                    transition.duration = animationDuration
                    TransitionManager.beginDelayedTransition(this, transition)
                }
            }
        }
        currentState = state
        updateChildrenVisibility()
        onStateChanged?.invoke(state)
    }
    
    private fun createTransition(animation: StateAnimation): Transition? = when (animation) {
        StateAnimation.NONE -> null
        StateAnimation.FADE -> Fade()
        StateAnimation.FADE_THROUGH -> MaterialFadeThrough()
        StateAnimation.SCALE_FADE -> MaterialFade()
    }
    
    private fun inflateStateView(state: ViewState, @LayoutRes layout: Int) {
        if (layout != 0) setViewForState(state, layout)
    }
    
    private fun updateChildrenVisibility() {
        val activeView = getView(currentState)
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            child.visibility = if (child === activeView) VISIBLE else GONE
        }
    }
    
    private companion object {
        const val KEY_SUPER_STATE = "superState"
        const val KEY_VIEW_STATE = "viewState"
    }
}
