package per.goweii.wanandroid.feature.main.activity

import android.os.Bundle
import per.goweii.wanandroid.base.BaseBindingActivity
import per.goweii.wanandroid.databinding.ActivityArticleListBinding
import per.goweii.wanandroid.feature.main.model.ChapterBean

/**
 * 路由占位文章列表页（供 [per.goweii.wanandroid.core.router.RouterMap.ARTICLE_LIST] 保留入口）。
 */
class ArticleListActivity :
    BaseBindingActivity<ActivityArticleListBinding>(ActivityArticleListBinding::inflate) {

    override fun initView(savedInstanceState: Bundle?) = Unit

    companion object {
        @JvmStatic
        fun start(chapterBean: ChapterBean) = Unit
    }
}
