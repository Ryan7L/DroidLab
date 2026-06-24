package com.ryan.wanandroid.common.base.mvvm

/**
 * 加载状态的密封类，用于表示不同类型的加载 UI 状态
 * 使用密封类而非枚举，是因为每个子类可以携带不同的数据
 */
sealed class LoadingState {

    /**
     * 对话框式加载（全屏遮罩 Loading）
     * @param isVisible 是否显示
     */
    data class Dialog(val isVisible: Boolean) : LoadingState()

    /**
     * 条形加载（顶部进度条 Loading）
     * @param isVisible 是否显示
     */
    data class Bar(val isVisible: Boolean) : LoadingState()

    /**
     * 清除所有加载状态（隐藏所有 Loading UI）
     */
    data object Clear : LoadingState()
}