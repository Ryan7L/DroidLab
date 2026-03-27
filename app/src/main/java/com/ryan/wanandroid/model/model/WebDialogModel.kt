package com.ryan.wanandroid.model.model

//import com.ryan.wanandroid.model.ArticleBean
//
///**
// * WebDialog 的数据载体，用密封类从类型层面区分两种完全不同的使用场景，
// * 消除原先用 singleTipMode / isSingleTipMode 做运行时区分的歧义。
// *
// * 两种场景互斥，不会混合使用：
// * - [SingleUrl]：纯网页预览，只有 URL，无文章概念，不需要书签/收藏/双击逻辑。
// * - [ArticleList]：文章列表浏览，携带完整 ArticleBean，支持书签/收藏/双击。
// */
//sealed class WebDialogModel {
//
//    /**
//     * 纯网页预览模式。
//     *
//     * 使用场景：从应用内任意入口打开一个外部链接，仅展示网页内容，
//     * 不涉及文章收藏、书签等业务逻辑。
//     *
//     * @param url 要加载的网页地址
//     */
//    data class SingleUrl(val url: String) : WebDialogModel()
//
//    /**
//     * 文章列表浏览模式。
//     *
//     * 使用场景：从文章列表打开，支持左右翻页、书签、收藏、双击收藏等完整交互。
//     *
//     * @param articles 文章列表，不能为空
//     * @param currPos  初始显示的页面位置，默认为第一页
//     */
//    data class ArticleList(
//        val articles: List<ArticleBean>,
//        val currPos: Int = 0
//    ) : WebDialogModel()
//}