package com.ryan.wanandroid.ui.module.book.vm

import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.base.mvvm.vm.emitError
import com.ryan.wanandroid.common.base.mvvm.vm.emitLoading
import com.ryan.wanandroid.common.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.BookChapterModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.repository.ReadingRecordRepo
import com.ryan.wanandroid.repository.WanRepo
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BookViewModel(
    private val wanRepo: WanRepo, private val readingRecordRepo: ReadingRecordRepo
) : BaseViewModel() {
    
    companion object {
        val Factory = viewModelFactory {
            initializer { BookViewModel(WanRepo(), ReadingRecordRepo()) }
        }
    }
    
    private var bookId: Int = -1
    var curPage = 0
        private set
    var isOver: Boolean = false
        private set
    
    private val _bookChapterUiState = createUiStateFlow<List<BookChapterModel>>()
    val bookChapterUiState = _bookChapterUiState.asStateFlow()
    
    var isRefresh: Boolean = false
        private set
    
    fun refresh(id: Int) {
        isRefresh = true
        bookId = id
        loadChapter(page = 0)
    }
    
    fun loadMore() {
        isRefresh = true
        if (isOver) return
        loadChapter(page = curPage + 1)
    }
    
    private fun loadChapter(page: Int) {
        if (bookId == -1) return
        viewModelScope.launch {
            _bookChapterUiState.emitLoading()
            runCatching {
                wanRepo.getBookChapters(page, bookId)
            }.onSuccess { data ->
                curPage = page
                handleResponse(data)
            }.onFailure {
                _bookChapterUiState.emitError()
            }
        }
    }
    
    private suspend fun handleResponse(data: PageModel<ArticleModel>?) {
        if (data == null) {
            _bookChapterUiState.emitSuccess(null)
            return
        }
        isOver = data.over
        val chapters = mergeReadingRecord(data.data)
        _bookChapterUiState.emitSuccess(chapters)
    }
    
    /**
     * 合并网络数据与本地阅读记录
     */
    private suspend fun mergeReadingRecord(
        netArticles: List<ArticleModel>
    ): List<BookChapterModel> {
        if (netArticles.isEmpty()) return emptyList()
        
        val recordMap = readingRecordRepo.getReadRecordByLinks(netArticles.map { it.link })
            .associateBy { it.link }
        
        return netArticles.map { article ->
            BookChapterModel(article).apply {
                recordMap[article.link]?.let { record ->
                    time = record.lastReadTime
                    percent = record.progress
                }
            }
        }
    }
}