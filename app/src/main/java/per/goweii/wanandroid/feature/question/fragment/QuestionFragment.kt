package per.goweii.wanandroid.feature.question.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.FragmentQuestionBinding
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.question.adapter.QuestionAdapter
import per.goweii.wanandroid.feature.question.viewmodel.QuestionViewModel
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.observePagedArticleState
import per.goweii.wanandroid.ui.util.setOnDoubleClickListener
import per.goweii.wanandroid.ui.util.setupPagedArticleList

/**
 * 问答（每日一问）Tab 页面（M3 视觉重构版）：
 * 对齐 `m3_question/screen.png`：顶部「每日一问 + 发起提问 tonal 胶囊」，列表采用专属 [QuestionAdapter] 卡片。
 */
class QuestionFragment :
    BaseBindingFragment<FragmentQuestionBinding>(FragmentQuestionBinding::inflate),
    ScrollTopHelper.ScrollTop {
    
    private val viewModel by viewModels<QuestionViewModel> {
        viewModelFactory { QuestionViewModel(appContainer.articleRepository) }
    }
    
    private lateinit var questionAdapter: QuestionAdapter
    
    /** 供宿主 [per.goweii.wanandroid.feature.main.fragment.MainFragment] 切至「问答」Tab 时同步状态栏深浅色图标。 */
    val darkStatusIcons: Boolean
        get() = EdgeToEdgeUtils.isLight(
            requireContext().themeColor(com.google.android.material.R.attr.colorSurface),
        )
    
    override fun initView(savedInstanceState: Bundle?) {
        binding.tvTitle.setOnDoubleClickListener { scrollTop() }
        binding.btnAsk.setOnClickListener {
            if (LoginGate.requireLogin(requireContext())) {
                ShareArticleActivity.start(requireContext())
            }
        }
        
        questionAdapter = QuestionAdapter(viewModel::toggleCollect)
        setupPagedArticleList(
            recyclerView = binding.rv,
            refreshLayout = binding.srl,
            multiStateView = binding.msv,
            adapter = questionAdapter,
            viewModel = viewModel,
            applyBottomInsets = false,
        )
    }
    
    override fun observeState() {
        observePagedArticleState(
            viewModel = viewModel,
            refreshLayout = binding.srl,
            multiStateView = binding.msv,
            submitArticles = questionAdapter::submitArticles,
            restoreCollection = questionAdapter::restoreCollection,
        )
    }
    
    override fun onResume() {
        super.onResume()
        viewModel.loadInitialIfNeeded()
    }
    
    override fun scrollTop() {
        if (view != null) ScrollTopHelper.smoothScrollTop(binding.rv)
    }
    
    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }
    
    companion object {
        @JvmStatic
        fun create() = QuestionFragment()
    }
}
