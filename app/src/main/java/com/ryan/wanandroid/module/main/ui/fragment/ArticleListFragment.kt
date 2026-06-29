package com.ryan.wanandroid.module.main.ui.fragment

import androidx.fragment.app.viewModels
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.core.utils.ext.viewBinding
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