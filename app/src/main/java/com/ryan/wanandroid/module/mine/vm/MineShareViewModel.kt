package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.widget.CollectView
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.ArticleDeleteEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.model.UserPageBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class MineShareViewModel: BaseViewModel() {
    private val _shareArticleState = MutableStateFlow<Result<ArticleListBean>?>(null)

    val shareArticleState = _shareArticleState.asStateFlow()
    fun getMineShareArticleList(page: Int, refresh: Boolean) {
        MineRequest.getMineShareArticleList(rxLife!!, refresh, page, object : RequestListener<UserPageBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: UserPageBean) {
                viewModelScope.launch {
                    _shareArticleState.value = Result.success(data.shareArticles)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _shareArticleState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun deleteMineShareArticle(item: ArticleBean) {
        addToRxLife(MineRequest.deleteMineShareArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                ArticleDeleteEvent.postWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                ToastMaker.showShort(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.setCollect(true)
                if (!v.isChecked) {
                    v.toggle()
                }
                CollectionEvent.postCollectWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (v.isChecked) {
                    v.toggle()
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun uncollect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                if (v.isChecked) {
                    v.toggle()
                }
                CollectionEvent.postUncollect(item.originId, item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (!v.isChecked) {
                    v.toggle()
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }
}