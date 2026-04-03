package com.ryan.wanandroid.module.main.vm

import android.text.TextUtils
import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.CollectionLinkBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.repository.BookmarkRepo
import com.ryan.wanandroid.repository.ReadHistoryRepo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class ArticleViewModel : BaseViewModel() {

    private val _collectEvent = MutableSharedFlow<Result<Unit>>()

    private val _unCollectEvent = MutableSharedFlow<Result<Unit>>()

    private val _addReadLaterEvent = MutableSharedFlow<Result<Unit>>()

    private val _removeReadLaterEvent = MutableSharedFlow<Result<Unit>>()

    val collectEvent = _collectEvent.asSharedFlow()

    val unCollectEvent = _unCollectEvent.asSharedFlow()

    val addReadLaterEvent = _addReadLaterEvent.asSharedFlow()

    val removeReadLaterEvent = _removeReadLaterEvent.asSharedFlow()

    var articleUrl: String = ""
    var articleTitle: String = ""
    var articleId: Int = -1
    var collectId: Int = -1
    var readLater: Boolean = false
    var collected: Boolean = false
    var userName: String = ""
    var userId: Int = -1
    private val bookmarkRepo = BookmarkRepo()
    private val readHistoryRepo = ReadHistoryRepo()

    fun collect() {
        if (articleId > 0) {
            collectArticle()
        } else {
            collectLink()
        }
    }

    private fun collectArticle() {
        addToRxLife(MainRequest.collectArticle(articleId, object : RequestListener<BaseBean?> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean?) {
                collected = true
                viewModelScope.launch {
                    _collectEvent.emit(Result.success(Unit))
                }
                CollectionEvent.postCollectWithArticleId(articleId)
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _collectEvent.emit(Result.failure(Exception(msg)))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    private fun collectLink() {
        addToRxLife(
            MainRequest.collectLink(
                articleTitle,
                articleUrl,
                object : RequestListener<CollectionLinkBean?> {
                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: CollectionLinkBean?) {
                        collected = true
                        collectId = data?.id ?: -1
                        viewModelScope.launch {
                            _collectEvent.emit(Result.success(Unit))
                        }
                        if (data?.id != null) {
                            CollectionEvent.postCollectWithCollectId(data.id)
                        }
                    }

                    override fun onFailed(code: Int, msg: String) {
                        viewModelScope.launch {
                            _collectEvent.emit(Result.failure(Exception(msg)))
                        }
                    }

                    override fun onError(handle: ExceptionHandle) {}
                    override fun onFinish() {}
                })
        )
    }

    fun uncollect() {
        if (articleId > 0) {
            uncollectArticle()
        } else {
            uncollectLink()
        }
    }

    fun uncollectArticle() {
        addToRxLife(MainRequest.uncollectArticle(articleId, object : RequestListener<BaseBean?> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean?) {
                collected = false
                collectId = -1
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.success(Unit))
                }

                CollectionEvent.postUnCollectWithArticleId(articleId)
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.failure(Exception(msg)))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun uncollectLink() {
        addToRxLife(MainRequest.uncollectLink(articleId, object : RequestListener<BaseBean?> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean?) {
                collected = false
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.success(Unit))
                }

                CollectionEvent.postUnCollectWithArticleId(articleId)
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.failure(Exception(msg)))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun addReadRecord(link: String, title: String, percent: Float) {
        if (TextUtils.isEmpty(link)) return
        if (TextUtils.isEmpty(title)) return
        if (TextUtils.equals(link, title)) return
        viewModelScope.launch {
            readHistoryRepo.addOrUpdateHistory(link, title, percent).onSuccess {
                if (it.time == it.lastTime) {
                    ReadRecordAddedEvent(it).post()
                } else {
                    val readRecordUpdateEvent = ReadRecordUpdateEvent(it.link)
                    readRecordUpdateEvent.time = it.lastTime
                    readRecordUpdateEvent.post()
                }
            }
        }
    }

    fun updateReadRecordTitle(link: String, title: String?) {
        if (TextUtils.isEmpty(link)) return
        if (TextUtils.isEmpty(title)) return
        if (TextUtils.equals(link, title)) return
        viewModelScope.launch {
            readHistoryRepo.updateArticleTitle(link, title!!).onSuccess {
                val readRecordUpdateEvent = ReadRecordUpdateEvent(it.link)
                readRecordUpdateEvent.title = it.title
                readRecordUpdateEvent.post()
            }
        }
    }

    fun updateReadRecordPercent(link: String, percent: Float) {
        if (TextUtils.isEmpty(link)) return
        val lastTime = System.currentTimeMillis()
        viewModelScope.launch {
            readHistoryRepo.updateReadProgress(link, percent, lastTime).onSuccess {
                val readRecordUpdateEvent = ReadRecordUpdateEvent(it.link)
                readRecordUpdateEvent.time = it.lastTime
                readRecordUpdateEvent.percent = it.percent
                readRecordUpdateEvent.post()
            }
        }
    }

    fun addReadLater() {
        viewModelScope.launch {
            bookmarkRepo.addBookmark(articleUrl, articleTitle).onSuccess {
                readLater = true
                _addReadLaterEvent.emit(Result.success(Unit))

            }.onFailure {
                _addReadLaterEvent.emit(Result.failure(Exception()))
            }
        }
    }

    fun removeReadLater() {
        viewModelScope.launch {
            bookmarkRepo.removeBookmark(articleUrl).onSuccess {
                readLater = false
                _removeReadLaterEvent.emit(Result.success(Unit))
            }.onFailure {
                _removeReadLaterEvent.emit(Result.failure(Exception()))
            }
        }
    }

    fun isReadLater(callback: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            bookmarkRepo.isBookmarked(articleUrl).onSuccess {
                    readLater = it
                    callback.invoke(false)
                }.onFailure {
                    readLater = false
                    callback.invoke(false)
                }
        }
    }

}