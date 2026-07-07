package com.ryan.wanandroid.module.main.vm

import android.text.TextUtils
import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.data.local.WanDb
import com.ryan.devdroid.data.repository.BookmarkRepository
import com.ryan.devdroid.data.repository.ReadingRecordRepository
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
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
    
    var articleUrl: String = ""
    var articleTitle: String = ""
    var articleId: Int = -1
    var collectId: Int = -1
    var readLater: Boolean = false
    var collected: Boolean = false
    var userName: String = ""
    var userId: Int = -1
    
    private var bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())
    private var readingRecordRepo = ReadingRecordRepository(WanDb.db().readingRecordDao())
    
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
            readingRecordRepo.addReadingRecord(link,title,percent).onSuccess {
                if (it.time == it.lastTime){
                    ReadRecordAddedEvent(it).post()
                }else{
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
            readingRecordRepo.updateTitle(link,title!!).onSuccess {
                val readRecordUpdateEvent = ReadRecordUpdateEvent(it!!.url)
                readRecordUpdateEvent.title = it.title
                readRecordUpdateEvent.post()
            }
        }
    }
    
    fun updateReadRecordPercent(link: String, percent: Float) {
        if (TextUtils.isEmpty(link)) return
        viewModelScope.launch {
            readingRecordRepo.updatePercent(link,percent).onSuccess {
                val readRecordUpdateEvent = ReadRecordUpdateEvent(it!!.url)
                readRecordUpdateEvent.time = it.lastTime
                readRecordUpdateEvent.percent = it.percent
                readRecordUpdateEvent.post()
            }
        }
    }
    
    fun addReadLater() {
        viewModelScope.launch {
            _addReadLaterEvent.emit(
                bookmarkRepo.addBookmark(articleUrl, articleTitle).map { readLater = true })
        }
    }
    
    fun removeReadLater() {
        viewModelScope.launch {
            _removeReadLaterEvent.emit(
                bookmarkRepo.deleteBookmarkByUrl(articleUrl).map { readLater = false })
        }
    }
    
    fun isReadLater(callback: (Boolean) -> Unit = {}) {
        
        viewModelScope.launch {
            bookmarkRepo.getBookmarkByUrl(articleUrl).onSuccess {
                readLater = true
                callback.invoke(true)
            }.onFailure {
                readLater = false
                callback.invoke(false)
            }
        }
    }
    
}