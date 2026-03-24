package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.CollectionLinkBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CollectionViewModel : BaseViewModel() {

    private val _articleState = MutableStateFlow<Result<ArticleListBean>?>(null)

    private val _linkState = MutableStateFlow<Result<List<CollectionLinkBean>>?>(null)


    val articleState = _articleState.asStateFlow()

    val linkState = _linkState.asStateFlow()


    fun getCollectArticleListCache(page: Int) {
        MineRequest.getCollectArticleListCache(page, object : RequestListener<ArticleListBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ArticleListBean) {
                viewModelScope.launch {
                    _articleState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getCollectArticleList(page: Int, refresh: Boolean) {
        MineRequest.getCollectArticleList(
            rxLife!!,
            refresh,
            page,
            object : RequestListener<ArticleListBean> {
                override fun onStart() {}

                override fun onSuccess(code: Int, data: ArticleListBean) {
                    viewModelScope.launch {
                        _articleState.value = Result.success(data)
                    }
                }

                override fun onFailed(code: Int, msg: String) {
                    viewModelScope.launch {
                        _articleState.value = Result.failure(Exception(msg))
                    }
                }

                override fun onError(handle: ExceptionHandle) {}

                override fun onFinish() {}
            })
    }

    fun updateCollectArticleList(page: Int) {
        MineRequest.updateCollectArticleList(rxLife!!, page)
    }

    fun uncollectArticle(item: ArticleBean, v: CollectView) {
        addToRxLife(
            MainRequest.uncollectArticle(
                item.id,
                item.originId,
                object : RequestListener<BaseBean> {
                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: BaseBean?) {
                        if (v.isChecked) v.toggle()
                        CollectionEvent.postUncollect(item.originId, item.id)
                    }

                    override fun onFailed(code: Int, msg: String) {
                        if (!v.isChecked) v.toggle()
                    }

                    override fun onError(handle: ExceptionHandle) {}

                    override fun onFinish() {}
                })
        )
    }

    fun getCollectLinkListCache() {
        MineRequest.getCollectLinkListCache(object : RequestListener<List<CollectionLinkBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<CollectionLinkBean>) {
                viewModelScope.launch {
                    _linkState.value = Result.success(data)
                }
            }
            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getCollectLinkList(refresh: Boolean) {
        MineRequest.getCollectLinkList(
            rxLife!!,
            refresh,
            object : RequestListener<List<CollectionLinkBean>> {
                override fun onStart() {}

                override fun onSuccess(code: Int, data: List<CollectionLinkBean>) {
                    viewModelScope.launch {
                        _linkState.value = Result.success(data)
                    }
                }

                override fun onFailed(code: Int, msg: String) {
                    viewModelScope.launch {
                        _linkState.value = Result.failure(Exception(msg))
                    }
                }

                override fun onError(handle: ExceptionHandle) {}

                override fun onFinish() {}
            })
    }

    fun updateCollectLinkList() {
        MineRequest.updateCollectLinkList(rxLife!!)
    }

    fun uncollectLink(item: CollectionLinkBean) {
        addToRxLife(MainRequest.uncollectLink(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postUncollectWithCollectId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                ToastMaker.showShort(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun updateCollectLink(item: CollectionLinkBean) {
        addToRxLife(
            MineRequest.updateCollectLink(
                item.id,
                item.name,
                item.link,
                object : RequestListener<CollectionLinkBean> {
                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: CollectionLinkBean) {
                        viewModelScope.launch {
                            // 直接更新 _linkState 中的列表
                            val current = _linkState.value?.getOrNull() ?: return@launch
                            val updated = current.map {
                                if (it.id == data.id) data else it
                            }
                            viewModelScope.launch {
                                _linkState.value = Result.success(updated)
                            }
                        }

                    }

                    override fun onFailed(code: Int, msg: String) {
                        ToastMaker.showShort(msg)
                    }

                    override fun onError(handle: ExceptionHandle) {}

                    override fun onFinish() {}
                })
        )
    }
}