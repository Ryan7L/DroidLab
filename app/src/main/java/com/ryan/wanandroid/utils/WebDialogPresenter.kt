package com.ryan.wanandroid.utils

import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.repository.BookmarkRepo
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import per.goweii.rxhttp.core.RxLife
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class WebDialogPresenter {
    private val mainScope = MainScope()

    private val bookmarkRepo = BookmarkRepo()
    private var rxLife: RxLife? = null
    private var isAttach = false

    fun attach() {
        rxLife = RxLife.create()
        isAttach = true
    }

    fun detach() {
        rxLife?.destroy()
        rxLife = null
        isAttach = false
    }

    fun collect(item: ArticleBean, v: CollectView) {
        rxLife?.add(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() = Unit
            override fun onError(handle: ExceptionHandle) = Unit
            override fun onFinish() = Unit

            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postCollectWithArticleId(item.id)
                item.isCollect = true
                if (!v.isChecked) v.toggle()
            }

            override fun onFailed(code: Int, msg: String) {
                if (v.isChecked) v.toggle()
            }
        }))
    }

    fun uncollect(item: ArticleBean, v: CollectView) {
        rxLife?.add(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() = Unit
            override fun onError(handle: ExceptionHandle) = Unit
            override fun onFinish() = Unit

            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postUnCollectWithArticleId(item.id)
                item.isCollect = false
                if (v.isChecked) v.toggle()
            }

            override fun onFailed(code: Int, msg: String) {
                if (!v.isChecked) v.toggle()
            }
        }))
    }

    fun addReadLater(articleUrl: String, articleTitle: String, callback: SimpleCallback<Boolean>) {
        mainScope.launch {
            bookmarkRepo.addBookmark(articleUrl,articleTitle)
                .onSuccess {
                    callback.onResult(true)
                }.onFailure {
                    callback.onResult(false)
                }
        }
    }

    fun removeReadLater(articleUrl: String, callback: SimpleCallback<Boolean>) {
        mainScope.launch {
            bookmarkRepo.removeBookmark(articleUrl)
                .onSuccess {
                    callback.onResult(true)
                }.onFailure {
                    callback.onResult(false)
                }
        }
    }

    fun isReadLater(articleUrl: String, callback: SimpleCallback<Boolean>) {
        mainScope.launch {
            bookmarkRepo.isBookmarked(link = articleUrl)
                .onSuccess {
                    callback.onResult(it)
                }.onFailure {
                    callback.onResult(false)
                }
        }
    }
}