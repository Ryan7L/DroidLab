package per.goweii.wanandroid.feature.book.model

import per.goweii.wanandroid.feature.main.model.ArticleBean

data class BookChapterBean(
    val articleBean: ArticleBean,
    var time: Long = 0L,
    var percent: Float = 0F,
)