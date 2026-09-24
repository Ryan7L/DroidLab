package com.ryan.wanandroid.feature.main.ui.fragment

import androidx.fragment.app.viewModels
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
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