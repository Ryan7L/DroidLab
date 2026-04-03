package com.ryan.wanandroid.ui.module.main.ui.activity

import androidx.activity.viewModels
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.ActivityArticleListBinding
import com.ryan.wanandroid.oldModel.model.ChapterBean


class ArticleListActivity : BaseMvvmActivity() {
    override val vb: ActivityArticleListBinding by viewBinding(ActivityArticleListBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    companion object {
        @JvmStatic
        fun start(chapterBean: ChapterBean) {

        }
    }

}