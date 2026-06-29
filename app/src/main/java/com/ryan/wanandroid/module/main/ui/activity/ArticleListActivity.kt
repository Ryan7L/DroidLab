package com.ryan.wanandroid.module.main.ui.activity

import androidx.activity.viewModels
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.ActivityArticleListBinding
import com.ryan.wanandroid.module.main.model.ChapterBean

/**
 * @author CuiZhen
 * @date 2020/3/22
 */
class ArticleListActivity : BaseMvvmActivity() {
    override val vb: ActivityArticleListBinding by viewBinding(ActivityArticleListBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    companion object {
        @JvmStatic
        fun start(chapterBean: ChapterBean) {

        }
    }

}