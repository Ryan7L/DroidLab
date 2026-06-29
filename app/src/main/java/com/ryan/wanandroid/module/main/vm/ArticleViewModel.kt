package com.ryan.wanandroid.module.main.vm

import android.text.TextUtils
import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.executor.ReadRecordExecutor
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.CollectionLinkBean
import com.ryan.wanandroid.module.main.model.MainRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class ArticleViewModel: BaseViewModel() {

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
    private var mReadLaterExecutor: ReadLaterExecutor = ReadLaterExecutor()
    private var mReadRecordExecutor: ReadRecordExecutor = ReadRecordExecutor()
    override fun onCleared() {
        super.onCleared()
        mReadRecordExecutor.destroy()
        mReadLaterExecutor.destroy()
    }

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
        addToRxLife(MainRequest.collectLink(articleTitle, articleUrl, object : RequestListener<CollectionLinkBean?> {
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
        }))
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
        mReadRecordExecutor.add(link, title, percent, {
            if (it.time == it.lastTime) {
                ReadRecordAddedEvent(it).post()
            } else {
                val readRecordUpdateEvent = ReadRecordUpdateEvent(it.link)
                readRecordUpdateEvent.time = it.lastTime
                readRecordUpdateEvent.post()
            }
        }, { })
    }

    fun updateReadRecordTitle(link: String, title: String?) {
        if (TextUtils.isEmpty(link)) return
        if (TextUtils.isEmpty(title)) return
        if (TextUtils.equals(link, title)) return
        mReadRecordExecutor?.updateTitle(link, title!!, {
            val readRecordUpdateEvent = ReadRecordUpdateEvent(it.link)
            readRecordUpdateEvent.title = it.title
            readRecordUpdateEvent.post()
        }, { })
    }

    fun updateReadRecordPercent(link: String, percent: Float) {
        mReadRecordExecutor ?: return
        if (TextUtils.isEmpty(link)) return
        val lastTime = System.currentTimeMillis()
        mReadRecordExecutor?.updatePercent(link, percent, lastTime, {
            val readRecordUpdateEvent = ReadRecordUpdateEvent(it.link)
            readRecordUpdateEvent.time = it.lastTime
            readRecordUpdateEvent.percent = it.percent
            readRecordUpdateEvent.post()
        }, {})
    }

    fun addReadLater() {
        mReadLaterExecutor.add(articleUrl, articleTitle, {
            readLater = true
            viewModelScope.launch {
                _addReadLaterEvent.emit(Result.success(Unit))
            }
        }, {
            viewModelScope.launch {
                _addReadLaterEvent.emit(Result.failure(Exception()))
            }
        })
    }

    fun removeReadLater() {
        mReadLaterExecutor.remove(articleUrl, {
            readLater = false
            viewModelScope.launch {
                _removeReadLaterEvent.emit(Result.success(Unit))
            }
        }, {
            viewModelScope.launch {
                _removeReadLaterEvent.emit(Result.failure(Exception()))
            }
        })
    }

    fun isReadLater(callback: (Boolean) -> Unit = {}) {
        mReadLaterExecutor.findByLink(articleUrl, {
            if (it.isNotEmpty()) {
                readLater = true
                callback.invoke(true)
            } else {
                readLater = false
                callback.invoke(false)
            }
        }, {
            readLater = false
            callback.invoke(false)
        })
    }

}