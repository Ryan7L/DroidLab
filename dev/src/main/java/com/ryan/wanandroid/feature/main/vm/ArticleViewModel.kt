package com.ryan.wanandroid.feature.main.vm

import android.text.TextUtils
import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.data.local.WanDb
import com.ryan.wanandroid.data.repository.BookmarkRepository
import com.ryan.wanandroid.data.repository.ReadingRecordRepository
import com.ryan.wanandroid.domain.model.WebModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.CollectionLinkBean
import com.ryan.wanandroid.model.MainRequest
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
    
    var webModel: WebModel = WebModel()
    
    
    private var bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())
    private var readingRecordRepo = ReadingRecordRepository(WanDb.db().readingRecordDao())
    
    fun collect() {
        if (webModel.id > 0) {
            collectArticle()
        } else {
            collectLink()
        }
    }
    
    private fun collectArticle() {
        addToRxLife(MainRequest.collectArticle(webModel.id, object : RequestListener<BaseBean?> {
            override fun onStart() {}
            
            override fun onSuccess(code: Int, data: BaseBean?) {
                webModel.favorite = true
                viewModelScope.launch {
                    _collectEvent.emit(Result.success(Unit))
                }
                CollectionEvent.postCollectWithArticleId(webModel.id)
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
                webModel.title, webModel.url, object : RequestListener<CollectionLinkBean?> {
                    override fun onStart() {}
                    
                    override fun onSuccess(code: Int, data: CollectionLinkBean?) {
                        webModel.favorite = true
                        webModel.favoriteId = data?.id ?: -1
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
        if (webModel.id > 0) {
            uncollectArticle()
        } else {
            uncollectLink()
        }
    }
    
    fun uncollectArticle() {
        addToRxLife(MainRequest.uncollectArticle(webModel.id, object : RequestListener<BaseBean?> {
            override fun onStart() {}
            
            override fun onSuccess(code: Int, data: BaseBean?) {
                webModel.favorite = false
                webModel.favoriteId = -1
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.success(Unit))
                }
                
                CollectionEvent.postUnCollectWithArticleId(webModel.id)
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
        addToRxLife(MainRequest.uncollectLink(webModel.id, object : RequestListener<BaseBean?> {
            override fun onStart() {}
            
            override fun onSuccess(code: Int, data: BaseBean?) {
                webModel.favorite = false
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.success(Unit))
                }
                
                CollectionEvent.postUnCollectWithArticleId(webModel.id)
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
            readingRecordRepo.addReadingRecord(link, title, percent).onSuccess {
                if (it.time == it.lastTime) {
                    ReadRecordAddedEvent(it).post()
                } else {
                    val readRecordUpdateEvent = ReadRecordUpdateEvent(it.url)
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
            readingRecordRepo.updateTitle(link, title!!).onSuccess { record ->
                record ?: return@onSuccess
                val readRecordUpdateEvent = ReadRecordUpdateEvent(record.url)
                readRecordUpdateEvent.title = record.title
                readRecordUpdateEvent.post()
            }
        }
    }
    
    fun updateReadRecordPercent(link: String, percent: Float) {
        if (TextUtils.isEmpty(link)) return
        viewModelScope.launch {
            readingRecordRepo.updatePercent(link, percent).onSuccess { record ->
                record ?: return@onSuccess
                val readRecordUpdateEvent = ReadRecordUpdateEvent(record.url)
                readRecordUpdateEvent.time = record.lastTime
                readRecordUpdateEvent.percent = record.percent
                readRecordUpdateEvent.post()
            }
        }
    }
    
    fun addReadLater() {
        viewModelScope.launch {
            _addReadLaterEvent.emit(
                bookmarkRepo.addBookmark(webModel.url, webModel.title)
                    .map { webModel.bookmark = true })
        }
    }
    
    fun removeReadLater() {
        viewModelScope.launch {
            _removeReadLaterEvent.emit(
                bookmarkRepo.deleteBookmarkByUrl(webModel.url).map { webModel.bookmark = false })
        }
    }
    
    fun isReadLater(callback: (Boolean) -> Unit = {}) {
        
        viewModelScope.launch {
            bookmarkRepo.getBookmarkByUrl(webModel.url).onSuccess {
                webModel.bookmark = true
                callback.invoke(true)
            }.onFailure {
                webModel.bookmark = false
                callback.invoke(false)
            }
        }
    }
    
}