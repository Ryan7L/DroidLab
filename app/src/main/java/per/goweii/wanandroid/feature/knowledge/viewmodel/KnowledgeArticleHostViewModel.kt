package per.goweii.wanandroid.feature.knowledge.viewmodel

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.state.PageViewState

/** 知识体系二级分类 Tab 数据项。 */
data class KnowledgeTabItem(
    val id: Int,
    val name: String,
)

/** 知识体系详情容器页 UI 状态快照。 */
data class KnowledgeArticleHostUiState(
    val title: String = "",
    val tabs: List<KnowledgeTabItem> = emptyList(),
    val initialPosition: Int = 0,
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val errorMessage: String? = null,
) {
    val viewState: PageViewState
        get() = when {
            tabs.isNotEmpty() -> PageViewState.CONTENT
            isLoading || !hasLoadedOnce -> PageViewState.LOADING
            errorMessage != null -> PageViewState.ERROR
            else -> PageViewState.EMPTY
        }
}

/**
 * 知识体系详情容器页 ViewModel：
 * - 支持直接传入一级分类 Tab 列表零网络秒开；
 * - 支持通过 `superChapterId` / `chapterId`（如文章标签/分类跳转）反查两级体系树并定位对应子 Tab；
 * - 管理顶部标题/Tab 双击置顶事件流（替代旧 `ScrollTopEvent`）。
 */
class KnowledgeArticleHostViewModel(
    private val repository: KnowledgeRepository,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(KnowledgeArticleHostUiState())
    val uiState: StateFlow<KnowledgeArticleHostUiState> = _uiState.asStateFlow()

    private val _scrollTopEvents = MutableSharedFlow<Int>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val scrollTopEvents: SharedFlow<Int> = _scrollTopEvents.asSharedFlow()

    private var initialized: Boolean = false
    private var querySuperChapterId: Int = -1
    private var queryChapterId: Int = -1
    private var loadJob: Job? = null

    /** 直接以已携带的子分类列表初始化（同实例仅初始化一次）。 */
    fun initDirect(title: String, tabs: List<KnowledgeTabItem>, initialPosition: Int) {
        if (initialized) return
        initialized = true
        val safePos = if (tabs.isEmpty()) 0 else initialPosition.coerceIn(0, tabs.lastIndex)
        _uiState.value = KnowledgeArticleHostUiState(
            title = title,
            tabs = tabs,
            initialPosition = safePos,
            isLoading = false,
            hasLoadedOnce = true,
            errorMessage = if (tabs.isEmpty()) "分类下暂无子目录" else null,
        )
    }

    /** 通过一级/二级分类 ID 反查知识体系树并定位对应 Tab。 */
    fun initByIds(superChapterId: Int, superChapterName: String, chapterId: Int) {
        if (initialized) return
        initialized = true
        querySuperChapterId = superChapterId
        queryChapterId = chapterId
        if (superChapterId <= 0 && chapterId <= 0) {
            _uiState.value = KnowledgeArticleHostUiState(
                title = superChapterName,
                hasLoadedOnce = true,
                errorMessage = "无效的知识体系分类参数",
            )
            return
        }
        _uiState.value = KnowledgeArticleHostUiState(
            title = superChapterName,
            isLoading = true,
        )
        loadSystemTree()
    }

    fun retry() {
        if (querySuperChapterId <= 0 && queryChapterId <= 0) return
        loadSystemTree()
    }

    fun requestScrollTop(position: Int) {
        if (position >= 0) {
            _scrollTopEvents.tryEmit(position)
        }
    }

    private fun loadSystemTree() {
        if (loadJob?.isActive == true) return
        loadJob = launchSafely {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val result = repository.getSystemTree()
                ensureActive()
                when (result) {
                    is AppResult.Success -> resolveTargetChapter(result.data)
                    is AppResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                hasLoadedOnce = true,
                                errorMessage = result.message,
                            )
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun resolveTargetChapter(tree: List<ChapterModel>) {
        var matchedSuper: ChapterModel? = tree.firstOrNull { it.id == querySuperChapterId }
        var matchedPos = 0
        if (matchedSuper == null) {
            outer@ for (superChapter in tree) {
                superChapter.children.forEachIndexed { index, child ->
                    if (child.id == queryChapterId) {
                        matchedSuper = superChapter
                        matchedPos = index
                        break@outer
                    }
                }
            }
        } else {
            val childIndex = matchedSuper.children.indexOfFirst { it.id == queryChapterId }
            if (childIndex >= 0) {
                matchedPos = childIndex
            }
        }

        val resolved = matchedSuper
        if (resolved == null || resolved.children.isEmpty()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    hasLoadedOnce = true,
                    errorMessage = "未找到对应知识体系分类",
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                title = resolved.name,
                tabs = resolved.children.map { child -> KnowledgeTabItem(child.id, child.name) },
                initialPosition = matchedPos.coerceIn(0, resolved.children.lastIndex),
                isLoading = false,
                hasLoadedOnce = true,
                errorMessage = null,
            )
        }
    }
}
