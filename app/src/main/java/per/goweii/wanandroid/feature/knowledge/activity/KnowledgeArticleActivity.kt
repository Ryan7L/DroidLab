package per.goweii.wanandroid.feature.knowledge.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.net.toUri
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.ui.adapter.MultiFragmentPagerAdapter
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.databinding.ActivityKnowledgeArticleBinding
import per.goweii.wanandroid.feature.knowledge.fragment.KnowledgeArticleFragment
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleHostViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeTabItem
import per.goweii.wanandroid.domain.model.wan.TagModel
import per.goweii.wanandroid.ui.indicator.MagicIndicatorUtils
import per.goweii.wanandroid.ui.state.MultiStateUtils

/**
 * 知识体系二级分类文章详情容器页（Kotlin + MVVM + ViewPager + MagicIndicator）。
 */
class KnowledgeArticleActivity :
    BaseBindingActivity<ActivityKnowledgeArticleBinding>(ActivityKnowledgeArticleBinding::inflate) {

    private val viewModel by viewModels<KnowledgeArticleHostViewModel> {
        viewModelFactory { KnowledgeArticleHostViewModel(appContainer.knowledgeRepository) }
    }

    private lateinit var pagerAdapter: MultiFragmentPagerAdapter<KnowledgeTabItem, KnowledgeArticleFragment>
    private var commonNavigator: CommonNavigator? = null
    private var lastSubmittedTabs: List<KnowledgeTabItem> = emptyList()
    private var hasAppliedInitialPosition: Boolean = false
    private var lastClickTime = 0L
    private var lastClickPos = 0

    override fun initView(savedInstanceState: Bundle?) {
        hasAppliedInitialPosition = savedInstanceState != null
        binding.abc.titleView.setOnClickListener {
            notifyScrollTop(binding.vp.currentItem)
        }
        binding.vp.configureStandard()
        pagerAdapter = MultiFragmentPagerAdapter(
            this,
            object : MultiFragmentPagerAdapter.FragmentCreator<KnowledgeTabItem, KnowledgeArticleFragment> {
                override fun create(data: KnowledgeTabItem, pos: Int): KnowledgeArticleFragment =
                    KnowledgeArticleFragment.create(data.id, pos)

                override fun getTitle(data: KnowledgeTabItem): String = data.name

                override fun getItemId(data: KnowledgeTabItem, pos: Int): Long = data.id.toLong()
            },
        )
        binding.vp.adapter = pagerAdapter
        commonNavigator = MagicIndicatorUtils.commonNavigator(
            binding.mi,
            binding.vp,
            pagerAdapter,
        ) { pos ->
            notifyScrollTop(pos)
        }
        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            if (state.title.isNotEmpty() && binding.abc.titleView.text?.toString() != state.title) {
                binding.abc.titleView.text = state.title
            }
            if (state.tabs != lastSubmittedTabs) {
                lastSubmittedTabs = state.tabs
                pagerAdapter.setDataList(state.tabs)
                commonNavigator?.notifyDataSetChanged()
                if (!hasAppliedInitialPosition && state.tabs.isNotEmpty()) {
                    hasAppliedInitialPosition = true
                    binding.vp.setCurrentItem(state.initialPosition, false)
                }
            }
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
        }
    }

    override fun loadData() {
        val directIds = intent.getIntArrayExtra(EXTRA_CHILD_IDS)
        val directNames = intent.getStringArrayExtra(EXTRA_CHILD_NAMES)
        val superChapterName = intent.getStringExtra(EXTRA_SUPER_CHAPTER_NAME).orEmpty()
        if (directIds != null && directNames != null && directIds.size == directNames.size) {
            val tabs = directIds.indices.map { i -> KnowledgeTabItem(directIds[i], directNames[i]) }
            val currPos = intent.getIntExtra(EXTRA_CURR_POS, 0)
            viewModel.initDirect(superChapterName, tabs, currPos)
        } else {
            val superChapterId = intent.getIntExtra(EXTRA_SUPER_CHAPTER_ID, -1)
            val chapterId = intent.getIntExtra(EXTRA_CHAPTER_ID, -1)
            viewModel.initByIds(superChapterId, superChapterName, chapterId)
        }
    }

    override fun onDestroy() {
        commonNavigator = null
        super.onDestroy()
    }

    private fun notifyScrollTop(pos: Int) {
        val now = System.currentTimeMillis()
        if (lastClickPos == pos && now - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            viewModel.requestScrollTop(binding.vp.currentItem)
        }
        lastClickPos = pos
        lastClickTime = now
    }

    companion object {
        private const val EXTRA_SUPER_CHAPTER_ID = "superChapterId"
        private const val EXTRA_SUPER_CHAPTER_NAME = "superChapterName"
        private const val EXTRA_CHAPTER_ID = "chapterId"
        private const val EXTRA_CHILD_IDS = "childIds"
        private const val EXTRA_CHILD_NAMES = "childNames"
        private const val EXTRA_CURR_POS = "currPos"

        @JvmStatic
        fun start(context: Context, chapter: ChapterModel, currPos: Int) {
            val intent = Intent(context, KnowledgeArticleActivity::class.java).apply {
                putExtra(EXTRA_SUPER_CHAPTER_NAME, chapter.name)
                putExtra(EXTRA_CHILD_IDS, chapter.children.map { it.id }.toIntArray())
                putExtra(EXTRA_CHILD_NAMES, chapter.children.map { it.name }.toTypedArray())
                putExtra(EXTRA_CURR_POS, currPos)
            }
            context.startActivity(intent)
        }

        @JvmStatic
        fun start(context: Context, superChapterId: Int, superChapterName: String?, chapterId: Int) {
            val intent = Intent(context, KnowledgeArticleActivity::class.java).apply {
                putExtra(EXTRA_SUPER_CHAPTER_NAME, superChapterName.orEmpty())
                putExtra(EXTRA_SUPER_CHAPTER_ID, superChapterId)
                putExtra(EXTRA_CHAPTER_ID, chapterId)
            }
            context.startActivity(intent)
        }

        @JvmStatic
        fun start(context: Context, tag: TagModel?) {
            if (tag == null) return
            startTag(context, tag.url)
        }

        @JvmStatic
        fun startTag(context: Context, url: String?) {
            if (url.isNullOrBlank()) return
            val chapterId = parseChapterIdFromTagUrl(url)
            if (chapterId > 0) {
                start(context, 0, "", chapterId)
            }
        }

        /** 解析标签链接中的分类 ID（如 `/wxarticle/list/410/1`、`/article/list/0?cid=440`）。 */
        internal fun parseChapterIdFromTagUrl(url: String): Int {
            return runCatching {
                val uri = Router.createUrlByPath(url).toUri()
                val cid = uri.getQueryParameter("cid")?.takeIf { it.isNotBlank() }
                    ?: uri.pathSegments?.getOrNull(2)
                cid?.toIntOrNull() ?: 0
            }.getOrDefault(0)
        }
    }
}
