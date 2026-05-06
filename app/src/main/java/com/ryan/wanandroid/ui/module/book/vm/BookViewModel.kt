package com.ryan.wanandroid.ui.module.book.vm

import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.BookChapterModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.BookRequest
import com.ryan.wanandroid.repository.ReadHistoryRepo
import com.ryan.wanandroid.repository.ReadingRecordRepo
import com.ryan.wanandroid.utils.ext.request
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BookViewModel(private val readingRecordRepo: ReadingRecordRepo) : BaseViewModel() {
    
    companion object{
        val Factory = viewModelFactory {
            initializer {
                BookViewModel(ReadingRecordRepo())
            }
        }
    }
    private val _bookDetailState = createUiStateFlow<BookDetailResult>()//MutableStateFlow<Result<BookDetailResult>?>(null)

    val bookDetailState = _bookDetailState.asStateFlow()
    private var readHistoryRepo = ReadHistoryRepo()
    fun getChapters(id: Int, page: Int) {
        request{ BookRequest.getBookChapterList(rxLife, id, page, it) }.onSuccess {
                fillReadHistory(it.toModel { d->d.toModel() })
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
     * 1. 将网络数据映射为 [BookChapterModel] 列表
     * 2. 批量查询本地阅读历史，以 link 为 key 建立索引
     * 3. 将阅读时间和进度注入对应的章节，无历史记录的章节保持默认值
     * 4. 封装为 [PageDto] 推送给 UI 层
     *
     * @param data 网络返回的文章列表数据，为 null 时直接返回
     */
    private fun fillReadHistory(data: PageModel<ArticleModel>?) = viewModelScope.launch {
        data ?: return@launch

        val chapterList = data.data.map { BookChapterModel(it) }
        val links = chapterList.map { it.articleModel.link }

        // 批量查询阅读历史，查询失败时降级为空列表，不阻断章节列表展示
        val historyMap = readHistoryRepo.getHistoryByLinks(links).getOrDefault(emptyList())
            .associateBy { it.link }

        chapterList.forEach { chapter ->
            historyMap[chapter.articleModel.link]?.let { history ->
                chapter.time = history.lastTime
                chapter.percent = history.percentFloat
            }
        }

        _bookDetailState.emitSuccess(BookDetailResult(
            chapterList, data.curPage, data.over
        ))

    }
}

data class BookDetailResult(val data: List<BookChapterModel>, val currPage: Int, val isOver: Boolean)