package com.ryan.wanandroid.ui.module.main.ui.fragment

import androidx.fragment.app.viewModels
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentArticleListBinding

/**
 * @author CuiZhen
 * @date 2020/3/22
 */
class ArticleListFragment : BaseMvvmFragment() {
    override val vb: FragmentArticleListBinding by viewBinding(FragmentArticleListBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    override fun loadData() {
    }
}