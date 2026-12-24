package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.databinding.FragmentUserArticleBinding
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.main.viewmodel.UserArticleViewModel
import per.goweii.wanandroid.ui.list.bindArticleList
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 广场文章列表页（Kotlin + MVVM + BRVAH 4 + 本地刷新库分页）。
 */
class UserArticleFragment :
    BaseBindingFragment<FragmentUserArticleBinding>(FragmentUserArticleBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<UserArticleViewModel> {
        viewModelFactory { UserArticleViewModel(appContainer.articleRepository) }
    }

    private var lastTitleClickTime: Long = 0L

    override fun initView(savedInstanceState: Bundle?) {
        binding.abc.titleView.setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastTitleClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(binding.rv)
            }
            lastTitleClickTime = now
        }
        binding.abc.rightView.setOnClickListener {
            ShareArticleActivity.start(requireContext())
        }
        viewLifecycleOwner.bindArticleList(binding.rv, binding.srl, binding.msv, viewModel)
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadInitialIfNeeded()
    }

    override fun scrollTop() {
        if (view != null) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic
        fun create(): UserArticleFragment = UserArticleFragment()
    }
}
