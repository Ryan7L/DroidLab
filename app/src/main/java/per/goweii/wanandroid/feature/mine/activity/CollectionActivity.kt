package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import android.content.Context
import android.view.View
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlinx.coroutines.launch
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.core.ext.openBrowser
import per.goweii.wanandroid.databinding.ActivityCollectionBinding
import per.goweii.wanandroid.databinding.PageRefreshListBinding
import per.goweii.wanandroid.feature.mine.adapter.CollectedArticleAdapter
import per.goweii.wanandroid.feature.mine.adapter.CollectionLinkAdapter
import per.goweii.wanandroid.feature.mine.dialog.EditCollectLinkDialog
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionArticleUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionArticleUiState
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionArticleViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionLinkUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionLinkUiState
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionLinkViewModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.FilterChipMotion
import per.goweii.wanandroid.ui.motion.TwoPageMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.configurePagedRefresh
import per.goweii.wanandroid.ui.util.configureRefreshOnly
import per.goweii.wanandroid.ui.util.setupLinearList
import per.goweii.wanandroid.ui.util.syncLoadMoreState

/**
 * 我的收藏页（纯 Activity + ViewPager2 视图分页：零 Fragment，保留左右跟手横滑、Filter Chips 实时计数、4 键侧滑收起与顶部新增网址）。
 */
class CollectionActivity :
    BaseBindingActivity<ActivityCollectionBinding>(ActivityCollectionBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val articleViewModel by viewModels<CollectionArticleViewModel> {
        viewModelFactory { CollectionArticleViewModel(appContainer.collectionRepository) }
    }

    private val linkViewModel by viewModels<CollectionLinkViewModel> {
        viewModelFactory { CollectionLinkViewModel(appContainer.collectionRepository) }
    }

    private lateinit var articleAdapter: CollectedArticleAdapter
    private lateinit var linkAdapter: CollectionLinkAdapter

    private var articlePageBinding: PageRefreshListBinding? = null
    private var linkPageBinding: PageRefreshListBinding? = null
    private val motion by lazy { UiMotion(this) }
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    private var lastClickTime: Long = 0L
    private var lastClickPos: Int = TAB_ARTICLE

    override fun initView(savedInstanceState: Bundle?) {
        supportFragmentManager.setFragmentResultListener(
            EditCollectLinkDialog.RESULT_KEY,
            this,
        ) { _, result ->
            val name = result.getString(EditCollectLinkDialog.ARG_NAME).orEmpty().trim()
            val link = result.getString(EditCollectLinkDialog.ARG_LINK).orEmpty().trim()
            val editId = result.getInt(EditCollectLinkDialog.ARG_ID, 0)
            if (editId > 0) {
                linkViewModel.updateWebsite(id = editId, name = name, link = link)
            } else if (name.isNotBlank() && link.isNotBlank()) {
                lifecycleScope.launch {
                    when (val result = appContainer.articleRepository.collectWebsite(name, link)) {
                        is AppResult.Success -> {
                            binding.vp.setCurrentItem(TAB_LINK, motion.enabled)
                            linkViewModel.retry()
                            ToastMaker.showShort(getString(R.string.col_collected_pill))
                        }

                        is AppResult.Error -> ToastMaker.showShort(result.message)
                    }
                }
            }
        }
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnAdd.setOnClickListener {
            EditCollectLinkDialog.showAdd(this)
        }

        articleAdapter = CollectedArticleAdapter(onUncollect = articleViewModel::uncollect)
        linkAdapter = CollectionLinkAdapter(
            onOpenDetail = { item ->
                UrlOpener.with(item.link)
                    .collectId(item.id)
                    .title(item.name)
                    .collected(true)
                    .open(this)
            },
            onCopyLink = { item ->
                copyText(item.link)
                ToastMaker.showShort(getString(R.string.copied))
            },
            onOpenBrowser = { item ->
                if (item.link.isBlank()) {
                    ToastMaker.showShort(getString(R.string.the_link_is_empty))
                } else {
                    openBrowser(item.link)
                }
            },
            onEdit = { item ->
                EditCollectLinkDialog.show(this, item)
            },
            onDelete = { item ->
                linkViewModel.deleteWebsite(id = item.id)
            },
        )

        binding.vp.configureStandard()
        binding.vp.offscreenPageLimit = 1
        binding.vp.adapter = object : RecyclerView.Adapter<ViewBindingViewHolder<PageRefreshListBinding>>() {
            override fun getItemCount(): Int = 2
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(
                parent: ViewGroup,
                viewType: Int,
            ): ViewBindingViewHolder<PageRefreshListBinding> {
                val pageBinding = PageRefreshListBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false,
                )
                if (viewType == TAB_ARTICLE) {
                    setupArticlePage(pageBinding)
                    articlePageBinding = pageBinding
                    renderArticlePage(pageBinding, articleViewModel.uiState.value)
                } else {
                    setupLinkPage(pageBinding)
                    linkPageBinding = pageBinding
                    renderLinkPage(pageBinding, linkViewModel.uiState.value)
                }
                return ViewBindingViewHolder(pageBinding)
            }

            override fun onBindViewHolder(
                holder: ViewBindingViewHolder<PageRefreshListBinding>,
                position: Int,
            ) = Unit
        }

        val articleChip = FilterChipMotion(binding.chipArticle)
        val linkChip = FilterChipMotion(binding.chipLink)
        fun renderChips(progress: Float) {
            binding.chipArticle.isSelected = progress < 0.5f
            binding.chipLink.isSelected = progress >= 0.5f
            articleChip.render(1f - progress)
            linkChip.render(progress)
        }
        val callback = TwoPageMotion(
            pager = binding.vp,
            render = ::renderChips,
            onMoving = { linkAdapter.closeAll() },
            onSelected = { position ->
                if (position == TAB_LINK) {
                    linkViewModel.loadInitialIfNeeded()
                } else {
                    articleViewModel.loadInitialIfNeeded()
                }
            },
        )
        pageChangeCallback = callback
        binding.vp.registerOnPageChangeCallback(callback)
        renderChips(binding.vp.currentItem.toFloat())
        binding.chipArticle.setOnClickListener { onChipClicked(TAB_ARTICLE) }
        binding.chipLink.setOnClickListener { onChipClicked(TAB_LINK) }
    }

    override fun observeState() {
        collectWhenStarted(articleViewModel.uiState) { state ->
            binding.chipArticle.text = if (state.totalCount > 0) {
                getString(R.string.col_tab_article_fmt, state.totalCount)
            } else {
                getString(R.string.col_tab_article)
            }
            articleAdapter.submitCollected(state.items, state.uncollectingIds)
            articlePageBinding?.let { renderArticlePage(it, state) }
        }
        collectWhenStarted(linkViewModel.uiState) { state ->
            binding.chipLink.text = if (state.items.isNotEmpty()) {
                getString(R.string.col_tab_link_fmt, state.items.size)
            } else {
                getString(R.string.col_tab_link)
            }
            linkAdapter.submitList(state.items)
            linkPageBinding?.let { renderLinkPage(it, state) }
        }
        collectWhenStarted(articleViewModel.uiEvents) { event ->
            when (event) {
                is CollectionArticleUiEvent.Error -> {
                    event.collectId?.let(articleAdapter::restoreCollection)
                    ToastMaker.showShort(event.message)
                }
            }
        }
        collectWhenStarted(linkViewModel.uiEvents) { event ->
            when (event) {
                is CollectionLinkUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        articleViewModel.loadInitialIfNeeded()
        linkViewModel.loadInitialIfNeeded()
    }

    override fun onDestroy() {
        pageChangeCallback?.let { binding.vp.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        articlePageBinding?.rv?.adapter = null
        linkPageBinding?.rv?.adapter = null
        articlePageBinding = null
        linkPageBinding = null
        super.onDestroy()
    }

    private fun setupArticlePage(pageBinding: PageRefreshListBinding) {
        pageBinding.srl.configurePagedRefresh(
            owner = this,
            onRefresh = articleViewModel::refreshForPageRequest,
            onLoadMore = articleViewModel::loadMoreForPageRequest,
        )
        pageBinding.rv.setupLinearList(articleAdapter)
        MultiStateHelper.setEmptyAndErrorClick(pageBinding.msv) { articleViewModel.retry() }
    }

    private fun setupLinkPage(pageBinding: PageRefreshListBinding) {
        pageBinding.srl.configureRefreshOnly(
            owner = this,
            onRefresh = linkViewModel::refreshForPageRequest,
        )
        pageBinding.rv.setupLinearList(linkAdapter)
        MultiStateHelper.setEmptyAndErrorClick(pageBinding.msv) { linkViewModel.retry() }
    }

    private fun renderArticlePage(pageBinding: PageRefreshListBinding, state: CollectionArticleUiState) {
        pageBinding.srl.syncLoadMoreState(
            hasItems = state.items.isNotEmpty(),
            hasMore = state.hasMore,
        )
        pageBinding.msv.renderPageState(state.viewState)
    }

    private fun renderLinkPage(pageBinding: PageRefreshListBinding, state: CollectionLinkUiState) {
        pageBinding.msv.renderPageState(state.viewState)
    }

    private fun onChipClicked(pos: Int) {
        if (binding.vp.currentItem == pos) {
            val now = System.currentTimeMillis()
            if (lastClickPos == pos && now - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                val rv = if (pos == TAB_ARTICLE) articlePageBinding?.rv else linkPageBinding?.rv
                rv?.let(ScrollTopHelper::smoothScrollTop)
            }
            lastClickPos = pos
            lastClickTime = now
        } else {
            binding.vp.setCurrentItem(pos, motion.enabled)
        }
    }

    companion object {
        private const val TAB_ARTICLE = 0
        private const val TAB_LINK = 1

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, CollectionActivity::class.java))
        }
    }
}
