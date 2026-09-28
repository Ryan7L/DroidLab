package com.ryan.wanandroid.feature.main.utils

import com.ryan.wanandroid.common.utils.listener.SimpleCallback
import com.ryan.wanandroid.common.widget.CollectView
import com.ryan.wanandroid.data.local.WanDb
import com.ryan.wanandroid.data.repository.BookmarkRepository
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.ArticleBean
import com.ryan.wanandroid.model.MainRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/8/31
 * GitHub: https://github.com/goweii
 */
class WebDialogPresenter {
    private var isAttach = false

    private val scope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
    
    fun attach() {
        
        isAttach = true
    }
    
    fun collect(item: ArticleBean, v: CollectView) {
        scope.launch {
            MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
                override fun onStart() {
                }
                
                override fun onSuccess(code: Int, data: BaseBean) {
                    CollectionEvent.postCollectWithArticleId(item.id)
                    item.isCollect = true
                    if (!v.isChecked) {
                        v.toggle()
                    }
                }
                
                override fun onFailed(code: Int, msg: String) {
                    if (v.isChecked) {
                        v.toggle()
                    }
                }
                
                override fun onError(handle: ExceptionHandle) {
                }
                
                override fun onFinish() {
                }
            })
        }
    }
    
    fun uncollect(item: ArticleBean, v: CollectView) {
        scope.launch {
            MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {
                override fun onStart() {
                }
                
                override fun onSuccess(code: Int, data: BaseBean) {
                    CollectionEvent.postUnCollectWithArticleId(item.id)
                    item.isCollect = false
                    if (v.isChecked) {
                        v.toggle()
                    }
                }
                
                override fun onFailed(code: Int, msg: String) {
                    if (!v.isChecked) {
                        v.toggle()
                    }
                }
                
                override fun onError(handle: ExceptionHandle) {
                }
                
                override fun onFinish() {
                }
            })
        }
    }
    
    private val bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())
    fun addReadLater(articleUrl: String, articleTitle: String, callback: SimpleCallback<Boolean>) {
        scope.launch {
            bookmarkRepo.addBookmark(articleUrl, articleTitle).onSuccess {
                if (isAttach) {
                    callback.onResult(true)
                }
            }.onFailure {
                if (isAttach) {
                    callback.onResult(false)
                }
            }
        }
    }
    
    fun removeReadLater(articleUrl: String, callback: SimpleCallback<Boolean>) {
        scope.launch {
            bookmarkRepo.deleteBookmarkByUrl(articleUrl).onSuccess {
                if (isAttach) {
                    callback.onResult(true)
                }
            }.onFailure {
                if (isAttach) {
                    callback.onResult(false)
                }
            }
        }
    }
    
    fun isReadLater(articleUrl: String, callback: SimpleCallback<Boolean>) {
        scope.launch {
            bookmarkRepo.getBookmarkByUrl(articleUrl).onSuccess {
                if (isAttach) {
                    callback.onResult(true)
                }
            }.onFailure {
                if (isAttach) {
                    callback.onResult(false)
                }
            }
        }
        
    }
    
    fun detach() {
        scope.cancel()
    }
}