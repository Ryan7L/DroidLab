package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.CollectedArticleDto
import com.ryan.wanandroid.model.dto.CollectedLinkDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.CollectedLinkModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.MainRequest
import com.ryan.wanandroid.http.request.MineRequest
import com.ryan.devdroid.common.ui.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CollectionViewModel : BaseViewModel() {

    private val _articleState = MutableStateFlow<Result<PageModel<ArticleModel>>?>(null)

    private val _linkState = MutableStateFlow<Result<List<CollectedLinkModel>>?>(null)


    val articleState = _articleState.asStateFlow()

    val linkState = _linkState.asStateFlow()


    fun getCollectArticleListCache(page: Int) {
        MineRequest.getCollectArticleListCache(page, object : RequestListener<PageDto<CollectedArticleDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: PageDto<CollectedArticleDto>) {
                viewModelScope.launch {
                    _articleState.value = Result.success(data.toModel { it.toModel() })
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
            object : RequestListener<PageDto<CollectedArticleDto>> {
                override fun onStart() {}

                override fun onSuccess(code: Int, data: PageDto<CollectedArticleDto>) {
                    viewModelScope.launch {
                        _articleState.value = Result.success(data.toModel { it.toModel() })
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

    fun uncollectArticle(item: ArticleModel, v: CollectView) {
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
        MineRequest.getCollectLinkListCache(object : RequestListener<List<CollectedLinkDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<CollectedLinkDto>) {
                viewModelScope.launch {
                    _linkState.value = Result.success(data.map { it.toModel() })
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
            object : RequestListener<List<CollectedLinkDto>> {
                override fun onStart() {}

                override fun onSuccess(code: Int, data: List<CollectedLinkDto>) {
                    viewModelScope.launch {
                        _linkState.value = Result.success(data.map { it.toModel() })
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

    fun uncollectLink(item: CollectedLinkModel) {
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

    fun updateCollectLink(item: CollectedLinkModel) {
        addToRxLife(
            MineRequest.updateCollectLink(
                item.id,
                item.name,
                item.link,
                object : RequestListener<CollectedLinkDto> {
                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: CollectedLinkDto) {
                        viewModelScope.launch {
                            // 直接更新 _linkState 中的列表
                            val current = _linkState.value?.getOrNull() ?: return@launch
                            val updated = current.map {
                               if (it.id == data.id) data else it
                            }
                            _linkState.value = Result.success(updated as List<CollectedLinkModel>)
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