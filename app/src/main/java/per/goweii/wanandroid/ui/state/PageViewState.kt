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

/** 标准列表使用默认图文。自定义空态或需要保留内容的页面自行渲染。 */
internal fun MultiStateView.renderPageState(state: PageViewState) {
    when (state) {
        PageViewState.CONTENT -> MultiStateUtils.toContent(this)
        PageViewState.LOADING -> MultiStateUtils.toLoading(this)
        PageViewState.ERROR -> MultiStateUtils.toError(this, force = true)
        PageViewState.EMPTY -> MultiStateUtils.toEmpty(this, force = true)
    }
}
