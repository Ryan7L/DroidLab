package com.ryan.wanandroid.module.book.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadRecordExecutor
import com.ryan.wanandroid.db.model.ReadRecordModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.book.model.BookChapterBean
import com.ryan.wanandroid.module.book.model.BookRequest
import com.ryan.wanandroid.module.main.model.ArticleListBean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import per.goweii.rxhttp.request.exception.ExceptionHandle
import kotlin.coroutines.resumeWithException

class BookDetailViewModel: BaseViewModel() {
    private val _bookDetailState = MutableStateFlow<Result<BookDetailResult>?>(null)

    val bookDetailState = _bookDetailState.asStateFlow()
    private  var readRecordExecutor: ReadRecordExecutor = ReadRecordExecutor()
    override fun onCleared() {
        super.onCleared()
        readRecordExecutor.destroy()
    }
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
        val records = getReadRecords(list)
        list.forEach { bookChapterBean ->
            records.find { it.link == bookChapterBean.articleBean.link }?.let { readRecordModel ->
                bookChapterBean.time = readRecordModel.lastTime
                bookChapterBean.percent = readRecordModel.percentFloat
            }
        }
        _bookDetailState.value = Result.success(BookDetailResult(
            list,data.curPage,data.isOver
        ))
    }

    private suspend fun getReadRecords(articles: List<BookChapterBean>) =
        suspendCancellableCoroutine<List<ReadRecordModel>> { continuation ->
            val links = articles.map { it.articleBean.link }
            readRecordExecutor.findByLinks(links, {
                continuation.resumeWith(Result.success(it))
            }, {
                continuation.resumeWithException(it)
            })
        }

}
data class BookDetailResult(val data: List<BookChapterBean>, val currPage: Int, val isOver: Boolean)