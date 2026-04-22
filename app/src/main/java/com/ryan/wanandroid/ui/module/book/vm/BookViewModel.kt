package com.ryan.wanandroid.ui.module.book.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.oldModel.bean.PageBean
import com.ryan.wanandroid.oldModel.model.ArticleBean
import com.ryan.wanandroid.oldModel.model.BookChapterBean
import com.ryan.wanandroid.oldModel.request.BookRequest
import com.ryan.wanandroid.repository.ReadHistoryRepo
import com.ryan.wanandroid.utils.ext.request
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BookViewModel : BaseViewModel() {
    private val _bookDetailState = createUiStateFlow<BookDetailResult>()//MutableStateFlow<Result<BookDetailResult>?>(null)

    val bookDetailState = _bookDetailState.asStateFlow()
    private var readHistoryRepo = ReadHistoryRepo()
    fun getChapters(id: Int, page: Int) {
        request(rxLife!!) { BookRequest.getBookChapterList(rxLife, id, page, it) }.onSuccess {
                fillReadHistory(it)
            }.onFailed {
                viewModelScope.launch {
//                    _bookDetailState.value = Result.failure(Exception(it))
                    _bookDetailState.emitError()
                }
            }
    }

    /**
     * 将阅读历史注入章节列表并推送结果。
     *
     * 流程：
     * 1. 将网络数据映射为 [BookChapterBean] 列表
     * 2. 批量查询本地阅读历史，以 link 为 key 建立索引
     * 3. 将阅读时间和进度注入对应的章节，无历史记录的章节保持默认值
     * 4. 封装为 [PageBean] 推送给 UI 层
     *
     * @param data 网络返回的文章列表数据，为 null 时直接返回
     */
    private fun fillReadHistory(data: PageBean<ArticleBean>?) = viewModelScope.launch {
        data ?: return@launch

        val chapterList = data.datas.map { BookChapterBean(it) }
        val links = chapterList.map { it.articleBean.link }

        // 批量查询阅读历史，查询失败时降级为空列表，不阻断章节列表展示
        val historyMap = readHistoryRepo.getHistoryByLinks(links).getOrDefault(emptyList())
            .associateBy { it.link }

        chapterList.forEach { chapter ->
            historyMap[chapter.articleBean.link]?.let { history ->
                chapter.time = history.lastTime
                chapter.percent = history.percentFloat
            }
        }

        _bookDetailState.emitSuccess(BookDetailResult(
            chapterList, data.curPage, data.over
        ))

    }
}

data class BookDetailResult(val data: List<BookChapterBean>, val currPage: Int, val isOver: Boolean)