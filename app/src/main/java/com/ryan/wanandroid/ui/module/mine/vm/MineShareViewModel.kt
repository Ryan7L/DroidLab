package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.ArticleDeleteEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.UserProfileDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.MainRequest
import com.ryan.wanandroid.http.request.MineRequest
import com.ryan.devdroid.common.ui.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class MineShareViewModel: BaseViewModel() {
    private val _shareArticleState = MutableStateFlow<Result<PageModel<ArticleModel>>?>(null)

    val shareArticleState = _shareArticleState.asStateFlow()
    fun getMineShareArticleList(page: Int, refresh: Boolean) {
        MineRequest.getMineShareArticleList(rxLife!!, refresh, page, object : RequestListener<UserProfileDto> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: UserProfileDto) {
                viewModelScope.launch {
                    _shareArticleState.value = Result.success(data.shareArticles.toModel { it.toModel() })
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

    fun deleteMineShareArticle(item: ArticleModel) {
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

    fun collect(item: ArticleModel, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.collect = true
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

    fun uncollect(item: ArticleModel, v: CollectView) {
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