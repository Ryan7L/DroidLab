package per.goweii.wanandroid.ui.state

/**
 * 通用页面主内容区四态枚举，供 MVVM 页面统一驱动 `MultiStateView`（Loading / Content / Empty / Error）。
 */
enum class PageViewState {
    LOADING,
    CONTENT,
    EMPTY,
    ERROR,
}
