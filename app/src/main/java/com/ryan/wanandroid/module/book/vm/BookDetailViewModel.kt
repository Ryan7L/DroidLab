package com.ryan.wanandroid.module.book.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.book.model.BookChapterBean
import com.ryan.wanandroid.module.book.model.BookRequest
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.repository.ReadHistoryRepo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class BookDetailViewModel : BaseViewModel() {
    private val _bookDetailState = MutableStateFlow<Result<BookDetailResult>?>(null)

    val bookDetailState = _bookDetailState.asStateFlow()
    private var readHistoryRepo = ReadHistoryRepo()
    fun getChapters(id: Int, page: Int) {
        BookRequest.getBookChapterList(rxLife, id, page, object : RequestListener<ArticleListBean> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: ArticleListBean) {
                fillReadHistory(data)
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
    private fun fillReadHistory(data: ArticleListBean?) = viewModelScope.launch {
        data ?: return@launch

        val chapterList = data.datas.map { BookChapterBean(it) }
        val links = chapterList.map { it.articleBean.link }

        // 批量查询阅读历史，查询失败时降级为空列表，不阻断章节列表展示
        val historyMap = readHistoryRepo.getHistoryByLinks(links).getOrDefault(emptyList())
            .associateBy { it.link } // 以 link 为 key 建立 Map，避免 O(n²) 的嵌套查找

        chapterList.forEach { chapter ->
            historyMap[chapter.articleBean.link]?.let { history ->
                chapter.time = history.lastTime
                chapter.percent = history.percentFloat
            }
        }

        _bookDetailState.value = Result.success(
            BookDetailResult(
                chapterList, data.curPage, data.isOver
            )
        )

    }
}

data class BookDetailResult(val data: List<BookChapterBean>, val currPage: Int, val isOver: Boolean)