package com.ryan.wanandroid.module.main.vm

import android.text.TextUtils
import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.data.local.WanDb
import com.ryan.devdroid.data.repository.BookmarkRepository
import com.ryan.devdroid.domain.model.BookmarkModel
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadRecordExecutor
import com.ryan.wanandroid.db.model.ReadRecordModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.ArticleBean
import com.ryan.wanandroid.model.CollectArticleEntity
import com.ryan.wanandroid.model.CollectionLinkBean
import com.ryan.wanandroid.model.MainRequest
import com.ryan.wanandroid.utils.listener.SimpleCallback
import com.ryan.wanandroid.utils.listener.SimpleListener
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class WebViewModel : BaseViewModel() {
    
    private val _collectEvent = MutableSharedFlow<Result<CollectArticleEntity>>()
    
    private val _unCollectEvent = MutableSharedFlow<Result<CollectArticleEntity>>()
    
    private val _isAddReadLaterEvent = MutableSharedFlow<BookmarkModel>()
    
    private val _addReadLaterEvent = MutableSharedFlow<Result<Unit>>()
    
    private val _deleteReadLaterEvent = MutableSharedFlow<Result<Unit>>()
    
    val collectEvent = _collectEvent.asSharedFlow()
    
    val unCollectEvent = _unCollectEvent.asSharedFlow()
    
    val isAddReadLaterEvent = _isAddReadLaterEvent.asSharedFlow()
    val addReadLaterEvent = _addReadLaterEvent.asSharedFlow()
    
    val deleteReadLaterEvent = _deleteReadLaterEvent.asSharedFlow()
    
    
    private val mCollectedList = ArrayList<CollectArticleEntity>(1)
    private val mReadLaterList = ArrayList<BookmarkModel>(1)
    
    //    private var mReadLaterExecutor: ReadLaterExecutor = ReadLaterExecutor()
    private var mReadRecordExecutor: ReadRecordExecutor = ReadRecordExecutor()
    
    override fun onCleared() {
        super.onCleared()
        mReadRecordExecutor.destroy()
//        mReadLaterExecutor.destroy()
    }
    
    fun addReadLater(model: BookmarkModel) {
        if (findReadLater(model.url) != null) return
        mReadLaterList.add(model)
    }
    
    fun removeReadLater(url: String) {
        val iterator = mReadLaterList.iterator()
        while (iterator.hasNext()) {
            if (TextUtils.equals(iterator.next().url, url)) {
                iterator.remove()
            }
        }
    }
    
    fun addCollected(entity: CollectArticleEntity) {
        if (findCollected(entity.url) != null) return
        mCollectedList.add(entity)
    }
    
    fun findReadLater(url: String): BookmarkModel? {
        for (model in mReadLaterList) {
            if (TextUtils.equals(model.url, url)) return model
        }
        return null
    }
    
    fun findCollected(url: String): CollectArticleEntity? {
        for (entity in mCollectedList) {
            if (TextUtils.equals(entity.url, url)) return entity
        }
        return null
    }
    
    fun collect(entity: CollectArticleEntity) {
        if (entity.isCollect) {
            addCollected(entity)
            viewModelScope.launch {
                _collectEvent.emit(Result.success(entity))
            }
            return
        }
        if (entity.articleId > 0) {
            collectArticle(entity.articleId, entity)
        } else {
            if (TextUtils.isEmpty(entity.author)) {
                collectLink(entity.title, entity.url, entity)
            } else {
                collectArticle(entity.title, entity.author, entity.url, entity)
            }
        }
    }
    
    fun uncollect(entity: CollectArticleEntity) {
        if (!entity.isCollect) {
            viewModelScope.launch {
                _unCollectEvent.emit(Result.success(entity))
            }
            return
        }
        if (entity.articleId > 0) {
            uncollectArticle(entity.articleId, entity)
        } else {
            uncollectLink(entity.collectId, entity)
        }
    }
    
    private fun collectArticle(id: Int, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.collectArticle(id, object : RequestListener<BaseBean> {
            override fun onStart() {
                showLoadingBar()
            }
            
            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postCollectWithArticleId(id)
                entity.setCollect(true)
                addCollected(entity)
                viewModelScope.launch {
                    _collectEvent.emit(Result.success(entity))
                }
            }
            
            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _collectEvent.emit(Result.failure(Exception(msg)))
                }
            }
            
            override fun onError(handle: ExceptionHandle) {}
            
            override fun onFinish() {
                dismissLoadingBar()
            }
        }))
    }
    
    private fun uncollectArticle(id: Int, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.uncollectArticle(id, object : RequestListener<BaseBean> {
            override fun onStart() {}
            
            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postUnCollectWithArticleId(id)
                entity.setCollect(false)
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.success(entity))
                }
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
    
    private fun collectArticle(
        title: String,
        author: String,
        link: String,
        entity: CollectArticleEntity
    ) {
        addToRxLife(
            MainRequest.collectArticle(
                title,
                author,
                link,
                object : RequestListener<ArticleBean> {
                    override fun onStart() {
                        showLoadingBar()
                    }
                    
                    override fun onSuccess(code: Int, data: ArticleBean) {
                        CollectionEvent.postCollectWithCollectId(data.id)
                        entity.setArticleId(data.id)
                        entity.setCollect(true)
                        addCollected(entity)
                        viewModelScope.launch {
                            _collectEvent.emit(Result.success(entity))
                        }
                    }
                    
                    override fun onFailed(code: Int, msg: String) {
                        viewModelScope.launch {
                            _collectEvent.emit(Result.failure(Exception(msg)))
                        }
                    }
                    
                    override fun onError(handle: ExceptionHandle) {}
                    
                    override fun onFinish() {
                        dismissLoadingBar()
                    }
                })
        )
    }
    
    private fun collectLink(title: String, link: String, entity: CollectArticleEntity) {
        addToRxLife(
            MainRequest.collectLink(
                title,
                link,
                object : RequestListener<CollectionLinkBean> {
                    override fun onStart() {
                        showLoadingBar()
                    }
                    
                    override fun onSuccess(code: Int, data: CollectionLinkBean) {
                        CollectionEvent.postCollectWithCollectId(data.id)
                        entity.setCollectId(data.id)
                        entity.setCollect(true)
                        addCollected(entity)
                        viewModelScope.launch {
                            _collectEvent.emit(Result.success(entity))
                        }
                    }
                    
                    override fun onFailed(code: Int, msg: String) {
                        viewModelScope.launch {
                            _collectEvent.emit(Result.failure(Exception(msg)))
                        }
                    }
                    
                    override fun onError(handle: ExceptionHandle) {}
                    
                    override fun onFinish() {
                        dismissLoadingBar()
                    }
                })
        )
    }
    
    private fun uncollectLink(id: Int, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.uncollectLink(id, object : RequestListener<BaseBean> {
            override fun onStart() {}
            
            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postUncollectWithCollectId(id)
                entity.setCollect(false)
                viewModelScope.launch {
                    _unCollectEvent.emit(Result.success(entity))
                }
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
    
    private val bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())
    
    fun addReadLater(link: String, title: String) {
        viewModelScope.launch {
            bookmarkRepo.addBookmark(link, title).onSuccess {
                bookmarkRepo.getBookmarkByUrl(link).map { addReadLater(it) }
                _addReadLaterEvent.emit(Result.success(Unit))
            }.onFailure {
                _addReadLaterEvent.emit(Result.failure(it))
            }
        }
    }
    
    fun deleteReadLater(link: String) {
        viewModelScope.launch {
            _deleteReadLaterEvent.emit(
                bookmarkRepo.deleteBookmarkByUrl(link).map { removeReadLater(link) })
        }
        
    }
    
    fun isAddedReadLater(link: String) {
        viewModelScope.launch {
            bookmarkRepo.getBookmarkByUrl(link).onSuccess {
                addReadLater(it)
                _isAddReadLaterEvent.emit(it)
            }
        }
    }
    
    fun addReadRecord(link: String, title: String, percent: Float) {
        mReadRecordExecutor ?: return
        if (TextUtils.isEmpty(link)) return
        val finalTitle = if (TextUtils.isEmpty(title)) link else title
        mReadRecordExecutor?.add(
            link,
            finalTitle,
            percent,
            object : SimpleCallback<ReadRecordModel> {
                override fun onResult(readRecordModel: ReadRecordModel) {
                    if (readRecordModel.time == readRecordModel.lastTime) {
                        ReadRecordAddedEvent(readRecordModel).post()
                    } else {
                        ReadRecordUpdateEvent(readRecordModel.link).apply {
                            setTime(readRecordModel.lastTime)
                        }.post()
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {}
            })
    }
    
    fun updateReadRecordTitle(link: String, title: String) {
        mReadRecordExecutor ?: return
        if (TextUtils.isEmpty(link)) return
        if (TextUtils.isEmpty(title)) return
        if (TextUtils.equals(link, title)) return
        mReadRecordExecutor?.updateTitle(link, title, object : SimpleCallback<ReadRecordModel> {
            override fun onResult(readRecordModel: ReadRecordModel) {
                ReadRecordUpdateEvent(readRecordModel.link).apply {
                    setTitle(readRecordModel.title)
                }.post()
            }
        }, object : SimpleListener {
            override fun onResult() {}
        })
    }
    
    fun updateReadRecordPercent(link: String, percent: Float) {
        mReadRecordExecutor ?: return
        if (TextUtils.isEmpty(link)) return
        val lastTime = System.currentTimeMillis()
        mReadRecordExecutor?.updatePercent(
            link,
            percent,
            lastTime,
            object : SimpleCallback<ReadRecordModel> {
                override fun onResult(readRecordModel: ReadRecordModel) {
                    ReadRecordUpdateEvent(readRecordModel.link).apply {
                        setTime(readRecordModel.lastTime)
                        setPercent(readRecordModel.percent)
                    }.post()
                }
            },
            object : SimpleListener {
                override fun onResult() {}
            })
    }
}