package com.ryan.wanandroid.utils.ext

import android.graphics.Color
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.drawable.toDrawable
import com.kennyc.view.MultiStateView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.utils.utils.ext.gone
import com.ryan.wanandroid.utils.utils.ext.visible
import com.ryan.wanandroid.utils.utils.listener.OnClickListener2

// ========== 状态判断 ==========

/**
 * 判断当前是否处于内容展示状态
 * @return true 表示当前为 CONTENT 状态
 */
fun MultiStateView.isContent(): Boolean {
    return viewState == MultiStateView.VIEW_STATE_CONTENT
}

// ========== 状态切换 ==========

/**
 * 切换到加载中状态，通常在发起网络请求前调用
 */
fun MultiStateView.toLoading() {
    viewState = MultiStateView.VIEW_STATE_LOADING
}

/**
 * 切换到内容展示状态，通常在数据加载成功后调用
 */
fun MultiStateView.toContent() {
    viewState = MultiStateView.VIEW_STATE_CONTENT
}

/**
 * 切换到空数据状态，并可自定义空状态视图的图标和文案
 *
 * @param force 是否强制切换到空状态。
 *              - true：无论当前是何状态，都强制切换
 *              - false（默认）：仅在当前 **不是** CONTENT 状态时才切换，
 *                避免已有内容时被意外覆盖
 * @param icon  空状态图标资源 ID，传 null 或 <= 0 时隐藏图标
 * @param text  空状态提示文案，传 null 或空字符串时隐藏文字
 */
@JvmOverloads
fun MultiStateView.toEmpty(
    force: Boolean = false,
    icon: Int? = R.drawable.ic_empty,
    text: String? = context.getString(R.string.nothing)
) {
    // 根据 force 标志决定是否执行状态切换
    if (force || viewState != MultiStateView.VIEW_STATE_CONTENT) {
        viewState = MultiStateView.VIEW_STATE_EMPTY
    }
    
    getView(MultiStateView.VIEW_STATE_EMPTY)?.apply {
        val iv = findViewById<ImageView>(R.id.iv_empty)
        if (icon == null || icon <= 0) {
            // 图标无效时，设置透明占位并隐藏 ImageView
            iv.setImageDrawable(Color.TRANSPARENT.toDrawable())
            iv.gone()
        } else {
            iv.setImageResource(icon)
            iv.visible()
        }
        
        val tv = findViewById<TextView>(R.id.tv_empty)
        if (text.isNullOrEmpty()) {
            // 文案为空时，清空文字并隐藏 TextView
            tv.text = ""
            tv.gone()
        } else {
            tv.text = text
            tv.visible()
        }
    }
}

/**
 * 切换到错误状态，并可自定义错误状态视图的图标和文案
 *
 * @param force 是否强制切换到错误状态。
 *              - true：无论当前是何状态，都强制切换
 *              - false（默认）：仅在当前 **不是** CONTENT 状态时才切换
 * @param icon  错误状态图标资源 ID，传 null 或 <= 0 时隐藏图标
 * @param text  错误状态提示文案，传 null 或空字符串时隐藏文字
 */
@JvmOverloads
fun MultiStateView.toError(
    force: Boolean = false,
    icon: Int? = R.drawable.ic_error,
    text: String? = context.getString(R.string.how_did_it_go_wrong_again)
) {
    // 根据 force 标志决定是否执行状态切换
    if (force || viewState != MultiStateView.VIEW_STATE_CONTENT) {
        viewState = MultiStateView.VIEW_STATE_ERROR
    }
    
    getView(MultiStateView.VIEW_STATE_ERROR)?.apply {
        val iv = findViewById<ImageView>(R.id.iv_error)
        if (icon == null || icon <= 0) {
            // 图标无效时，设置透明占位并隐藏 ImageView
            iv.setImageDrawable(Color.TRANSPARENT.toDrawable())
            iv.gone()
        } else {
            iv.setImageResource(icon)
            iv.visible()
        }
        
        val tv = findViewById<TextView>(R.id.tv_error)
        if (text.isNullOrEmpty()) {
            // 文案为空时，清空文字并隐藏 TextView
            tv.text = ""
            tv.gone()
        } else {
            tv.text = text
            tv.visible()
        }
    }
}

// ========== 点击事件 ==========

/**
 * 同时为空状态和错误状态设置点击回调（二者共用同一个回调）
 *
 * 使用 Kotlin 函数类型 `() -> Unit` 替代 SimpleListener 接口，
 * 调用侧可直接传入 lambda，无需额外定义匿名类，更符合 Kotlin 惯用法。
 *
 * 示例：
 * ```kotlin
 * multiStateView.setEmptyAndErrorClick { viewModel.retry() }
 * ```
 *
 * @param onClick 点击时触发的回调函数
 */
fun MultiStateView.setEmptyAndErrorClick(onClick: () -> Unit) {
    setEmptyClick(onClick)
    setErrorClick(onClick)
}

/**
 * 为空状态视图设置点击回调
 *
 * 内部使用 [OnClickListener2] 封装，可自动处理防重复点击等逻辑。
 *
 * 示例：
 * ```kotlin
 * multiStateView.setEmptyClick { viewModel.reload() }
 * ```
 *
 * @param onClick 点击时触发的回调函数
 */
fun MultiStateView.setEmptyClick(onClick: () -> Unit) {
    getView(MultiStateView.VIEW_STATE_EMPTY)
        ?.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                // 将 View 点击事件转发给外部 lambda，屏蔽 View 参数
                onClick()
            }
        })
}

/**
 * 为错误状态视图设置点击回调
 *
 * 内部使用 [OnClickListener2] 封装，可自动处理防重复点击等逻辑。
 *
 * 示例：
 * ```kotlin
 * multiStateView.setErrorClick { viewModel.retry() }
 * ```
 *
 * @param onClick 点击时触发的回调函数
 */
fun MultiStateView.setErrorClick(onClick: () -> Unit) {
    getView(MultiStateView.VIEW_STATE_ERROR)
        ?.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                // 将 View 点击事件转发给外部 lambda，屏蔽 View 参数
                onClick()
            }
        })
}