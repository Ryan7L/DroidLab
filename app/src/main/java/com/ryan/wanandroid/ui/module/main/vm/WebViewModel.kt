package com.ryan.wanandroid.ui.module.main.vm

import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.http.request.MainRequest
import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.model.model.CollectArticleEntity
import com.ryan.wanandroid.repository.BookmarkRepo
import com.ryan.wanandroid.repository.ReadingRecordRepo
import com.ryan.wanandroid.utils.ext.request
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

data class CollectEventResult(val data: Result<CollectArticleEntity>, val isCollected: Boolean)
data class BookmarkEventResult(val result: Result<Unit>, val isAdd: Boolean)

class WebViewModel(
    private val bookmarkRepo: BookmarkRepo,
//    private val readRecordRepo: ReadHistoryRepo,
    private val readingRecordRepo: ReadingRecordRepo
) : BaseViewModel() {
    companion object {
        val Factory = viewModelFactory {
            initializer {
                WebViewModel(BookmarkRepo(), ReadingRecordRepo())
            }
        }
    }
    
    private val _collectEvent = MutableSharedFlow<CollectEventResult>()
    private val _bookmarkEvent = MutableSharedFlow<BookmarkEventResult>()
    private val _isAddReadLaterEvent = MutableSharedFlow<BookmarkEntity>()
    
    val collectEvent = _collectEvent.asSharedFlow()
    val bookmarkEvent = _bookmarkEvent.asSharedFlow()
    val isAddReadLaterEvent = _isAddReadLaterEvent.asSharedFlow()
    
    // 使用 HashMap 将查找复杂度从 O(n) 降至 O(1)
    private val collectedMap = HashMap<String, CollectArticleEntity>()
    private val readLaterMap = HashMap<String, BookmarkEntity>()
    
    // ---- 缓存管理 ----
    
    
    fun findCollected(url: String): CollectArticleEntity? = collectedMap[url]
    
    fun addCollected(entity: CollectArticleEntity) {
        collectedMap.getOrPut(entity.url) { entity }
    }
    
    fun addReadLater(model: BookmarkEntity) {
        readLaterMap.getOrPut(model.link) { model }
    }
    
    fun removeReadLater(url: String) {
        readLaterMap.remove(url)
    }
    
    fun findReadLater(url: String): BookmarkEntity? = readLaterMap[url]
    
    // ---- 收藏 ----
    
    fun collect(entity: CollectArticleEntity) {
        if (entity.isCollect) {
            addCollected(entity)
            emitCollect(Result.success(entity), isCollected = true)
            return
        }
        when {
            entity.articleId > 0 -> collectArticleById(entity.articleId, entity)
            entity.author.isEmpty() -> collectLink(entity.title, entity.url, entity)
            else -> collectArticleByMeta(entity.title, entity.author, entity.url, entity)
        }
    }
    
    fun unCollect(entity: CollectArticleEntity) {
        if (!entity.isCollect) {
            emitCollect(Result.success(entity), isCollected = false)
            return
        }
        if (entity.articleId > 0) {
            unCollectArticle(entity.articleId, entity)
        } else {
            unCollectLink(entity.collectId, entity)
        }
    }
    
    private fun collectArticleById(id: Int, entity: CollectArticleEntity) {
        request { MainRequest.collectArticle(id, it) }.onSuccess {
                CollectionEvent.postCollectWithArticleId(id)
                entity.isCollect = true
                addCollected(entity)
                emitCollect(Result.success(entity), isCollected = true)
            }.onFailed { emitCollect(Result.failure(Exception(it)), isCollected = true) }
    }
    
    private fun unCollectArticle(id: Int, entity: CollectArticleEntity) {
        request { MainRequest.uncollectArticle(id, it) }.onSuccess {
                CollectionEvent.postUnCollectWithArticleId(id)
                entity.isCollect = false
                emitCollect(Result.success(entity), isCollected = false)
            }.onFailed { emitCollect(Result.failure(Exception(it)), isCollected = false) }
    }
    
    private fun collectArticleByMeta(
        title: String, author: String, link: String, entity: CollectArticleEntity
    ) {
        request { MainRequest.collectArticle(title, author, link, it) }.onSuccess {
                CollectionEvent.postCollectWithCollectId(it.id)
                entity.articleId = it.id
                entity.isCollect = true
                addCollected(entity)
                emitCollect(Result.success(entity), isCollected = true)
            }.onFailed { emitCollect(Result.failure(Exception(it)), isCollected = true) }
    }
    
    private fun collectLink(title: String, link: String, entity: CollectArticleEntity) {
        request { MainRequest.collectLink(title, link, it) }.onSuccess {
                CollectionEvent.postCollectWithCollectId(it.id)
                entity.collectId = it.id
                entity.isCollect = true
                addCollected(entity)
                emitCollect(Result.success(entity), isCollected = true)
            }.onFailed { emitCollect(Result.failure(Exception(it)), isCollected = true) }
    }
    
    private fun unCollectLink(id: Int, entity: CollectArticleEntity) {
        request { MainRequest.uncollectLink(id, it) }.onSuccess {
                CollectionEvent.postUncollectWithCollectId(id)
                entity.isCollect = false
                emitCollect(Result.success(entity), isCollected = false)
            }.onFailed { emitCollect(Result.failure(Exception(it)), isCollected = false) }
    }
    
    // ---- 稍后阅读（书签）----
    
    fun addReadLater(link: String, title: String) {
        viewModelScope.launch {
            bookmarkRepo.addBookmark(link, title).onSuccess {
                    addReadLater(it)
                    _bookmarkEvent.emit(BookmarkEventResult(Result.success(Unit), isAdd = true))
                }.onFailure {
                    _bookmarkEvent.emit(BookmarkEventResult(Result.failure(it), isAdd = true))
                }
        }
    }
    
    fun deleteReadLater(link: String) {
        viewModelScope.launch {
            bookmarkRepo.removeBookmark(link).onSuccess {
                    removeReadLater(link)
                    _bookmarkEvent.emit(BookmarkEventResult(Result.success(Unit), isAdd = false))
                }.onFailure {
                    _bookmarkEvent.emit(BookmarkEventResult(Result.failure(it), isAdd = false))
                }
        }
    }
    
    fun isAddedReadLater(link: String) {
        viewModelScope.launch {
            bookmarkRepo.getBookmarkByLink(link).onSuccess { entity ->
                    entity?.let {
                        addReadLater(it)
                        _isAddReadLaterEvent.emit(it)
                    }
                }
        }
    }
    
    // ---- 阅读记录 ----
    
    fun addReadRecord(link: String, title: String, percent: Float) {
        if (link.isEmpty()) return
        val finalTitle = title.takeIf { it.isNotEmpty() } ?: link
        viewModelScope.launch {
            readingRecordRepo.addOrUpdateHistory(link, finalTitle, percent).onSuccess {
                if (it.createdTime == it.lastReadTime) {
                    ReadRecordAddedEvent(it).post()
                } else {
                    ReadRecordUpdateEvent(it.link).apply { time = it.lastReadTime }.post()
                }
            }
        }
        
    }
    
    fun updateReadRecordTitle(link: String, title: String) {
        if (link.isEmpty() || title.isEmpty() || link == title) return
        viewModelScope.launch {
            readingRecordRepo.updateTitle(link, title).onSuccess {
                ReadRecordUpdateEvent(it.link).apply { setTitle(it.title) }.post()
                
            }
            
        }
    }
    
    fun updateReadRecordPercent(link: String, percent: Float) {
        if (link.isEmpty()) return
        val lastTime = System.currentTimeMillis()
        viewModelScope.launch {
            readingRecordRepo.updateReadProgress(link, percent, lastTime).onSuccess {
                ReadRecordUpdateEvent(it.link).apply {
                    time = it.lastReadTime
                    setPercent(it.percent)
                }.post()
            }
        }
    }
    
    // ---- 私有辅助 ----
    
    private fun emitCollect(result: Result<CollectArticleEntity>, isCollected: Boolean) {
        viewModelScope.launch {
            _collectEvent.emit(CollectEventResult(result, isCollected))
        }
    }
}