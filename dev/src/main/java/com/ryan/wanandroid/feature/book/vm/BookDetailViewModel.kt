package com.ryan.wanandroid.feature.book.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.data.local.WanDb
import com.ryan.wanandroid.data.repository.ReadingRecordRepository
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.ArticleListBean
import com.ryan.wanandroid.model.BookChapterBean
import com.ryan.wanandroid.model.BookRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.rxhttp.request.exception.ExceptionHandle

class BookDetailViewModel() : BaseViewModel() {
    private val _bookDetailState = MutableStateFlow<Result<BookDetailResult>?>(null)
    
    val bookDetailState = _bookDetailState.asStateFlow()
    private val readingRecordRepo = ReadingRecordRepository(WanDb.db().readingRecordDao())
    fun getChapters(id: Int, page: Int) {
        BookRequest.getBookChapterList(rxLife, id, page, object : RequestListener<ArticleListBean> {
            override fun onStart() {
            }
            
            override fun onSuccess(code: Int, data: ArticleListBean) {
                fillReadRecord(data)
            }
            
            override fun onFailed(code: Int, msg: String?) {
                viewModelScope.launch {
                    _bookDetailState.value = Result.failure(Exception(msg))
                }
            }
            
            override fun onError(handle: ExceptionHandle?) {
            }
            
            override fun onFinish() {
            }
        })
    }
    
    private fun fillReadRecord(data: ArticleListBean) = viewModelScope.launch {
        val list = withContext(Dispatchers.Default) {
            data.datas.map { BookChapterBean(it) }
        }
        
        val urls = list.map { it.articleBean.link }
        
        readingRecordRepo.getReadingRecordList(urls).onSuccess { records ->
                list.forEach { chapter ->
                    records.find { it.url == chapter.articleBean.link }?.let { record ->
                        chapter.time = record.lastTime
                        chapter.percent = record.percent
                    }
                }
            }.onFailure {
                // 阅读记录查询失败不应该阻塞整个章节列表的展示，
                // 忽略即可：章节继续用默认的 time/percent 展示，只是缺少"上次读到哪"的标记
            }
        
        _bookDetailState.value = Result.success(
            BookDetailResult(list, data.curPage, data.isOver)
        )
    }
    
}

data class BookDetailResult(val data: List<BookChapterBean>, val currPage: Int, val isOver: Boolean)