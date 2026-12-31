package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.FragmentSquareBinding
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.main.viewmodel.SquareViewModel
import per.goweii.wanandroid.ui.adapter.ArticleAdapter
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.observePagedArticleState
import per.goweii.wanandroid.ui.util.setOnDoubleClickListener
import per.goweii.wanandroid.ui.util.setupPagedArticleList

/**
 * 广场文章列表页（M3 视觉重构版）：
 * 顶部「广场分享 + 分享文章 tonal 胶囊」，列表复用共享 [ArticleAdapter]。
 */
class SquareFragment :
    BaseBindingFragment<FragmentSquareBinding>(FragmentSquareBinding::inflate),
    ScrollTopHelper.ScrollTop {
    
    private val viewModel by viewModels<SquareViewModel> {
        viewModelFactory { SquareViewModel(appContainer.articleRepository) }
    }
    
    private lateinit var articleAdapter: ArticleAdapter
    
    /** 供宿主 [MainFragment] 切至「广场」Tab 时同步状态栏深浅色图标。 */
    val darkStatusIcons: Boolean
        get() = EdgeToEdgeUtils.isLight(
            requireContext().themeColor(com.google.android.material.R.attr.colorSurface),
        )
    
    override fun initView(savedInstanceState: Bundle?) {
        binding.tvTitle.setOnDoubleClickListener { scrollTop() }
        binding.btnShare.setOnClickListener {
            if (LoginGate.requireLogin(requireContext())) {
                ShareArticleActivity.start(requireContext())
            }
        }
        
        articleAdapter = ArticleAdapter(onCollect = viewModel::toggleCollect)
        setupPagedArticleList(
            recyclerView = binding.rv,
            refreshLayout = binding.srl,
            multiStateView = binding.msv,
            adapter = articleAdapter,
            viewModel = viewModel,
            applyBottomInsets = false,
        )
    }
    
    override fun observeState() {
        observePagedArticleState(
            viewModel = viewModel,
            refreshLayout = binding.srl,
            multiStateView = binding.msv,
            submitArticles = articleAdapter::submitArticles,
            restoreCollection = articleAdapter::restoreCollection,
        )
    }
    
    override fun onResume() {
        super.onResume()
        viewModel.loadInitialIfNeeded()
    }
    
    override fun scrollTop() {
        if (view != null) {
            ScrollTopHelper.smoothScrollTop(binding.rv)
        }
    }
    
    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }
    
    companion object {
        @JvmStatic
        fun create(): SquareFragment = SquareFragment()
    }
}
