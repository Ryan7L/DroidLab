package per.goweii.wanandroid.core.router

import android.content.Context
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.TagModel
import per.goweii.wanandroid.feature.home.activity.UserPageActivity
import per.goweii.wanandroid.feature.knowledge.activity.KnowledgeArticleActivity

/**
 * 文章卡片（作者、分类、标签、正文）的共享导航入口。
 *
 * 复用既有 `Activity.start` 与 [UrlOpener]（保留原 Intent 参数与返回栈），
 * 让 `ui/adapter` 不再直接导入 feature 页面。与 `RouterMap` 一样属于“必须知道目标组件”的合理例外。
 */
object ArticleCardRouter {
    fun openArticle(context: Context, article: ArticleModel) {
        UrlOpener.with(article).open(context)
    }
    
    fun openAuthor(context: Context, article: ArticleModel) {
        UserPageActivity.start(context, article.userId)
    }
    
    fun openCategory(context: Context, article: ArticleModel) {
        KnowledgeArticleActivity.start(
            context,
            article.superChapterId,
            article.superChapterName,
            article.chapterId,
        )
    }
    
    fun openTag(context: Context, tag: TagModel) {
        KnowledgeArticleActivity.startTag(context, tag.url)
    }
}
