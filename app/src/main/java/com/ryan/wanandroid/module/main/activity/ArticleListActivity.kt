package com.ryan.wanandroid.module.main.activity

import android.view.LayoutInflater
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.databinding.ActivityArticleListBinding
import com.ryan.wanandroid.module.main.model.ChapterBean

/**
 * @author CuiZhen
 * @date 2020/3/22
 */
class ArticleListActivity : BaseActivity<BasePresenter<BaseView>, ActivityArticleListBinding>() {

    companion object {
        @JvmStatic
        fun start(chapterBean: ChapterBean) {

        }
    }

    override fun initViewBinding(inflater: LayoutInflater): ActivityArticleListBinding {
        return ActivityArticleListBinding.inflate(inflater)
    }

    override fun initPresenter(): BasePresenter<BaseView>? = null

    override fun initView() {
    }

    override fun loadData() {
    }
}