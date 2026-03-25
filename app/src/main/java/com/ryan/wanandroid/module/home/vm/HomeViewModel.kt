package com.ryan.wanandroid.module.home.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.home.model.BannerBean
import com.ryan.wanandroid.module.home.model.HomeRequest
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.widget.CollectView
import com.youth.banner.Banner
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class HomeViewModel: BaseViewModel() {
    private val _allFail = MutableSharedFlow<Unit>()

    private val _bannerState = MutableStateFlow<Result<List<BannerBean>>?>(null)

    private val _articleState = MutableStateFlow<Result<ArticleListBean>?>(null)

    private val _topArticleState = MutableStateFlow<Result<List<ArticleBean>>?>(null)


    val allFail = _allFail.asSharedFlow()

    val bannerState = _bannerState.asStateFlow()

    val articleState = _articleState.asStateFlow()

    val topArticleState = _topArticleState.asStateFlow()

    private var isGetBannerSuccess = false
    private var isGetArticleListSuccess = false
    private var isGetTopArticleListSuccess = false
    private fun isAllFailed() {
        if (!isGetBannerSuccess && !isGetArticleListSuccess && !isGetTopArticleListSuccess) {
            viewModelScope.launch { _allFail.emit(Unit) }
        }
    }

    fun getBanner() {
        HomeRequest.getBanner(rxLife, object : RequestListener<List<BannerBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<BannerBean>) {
                isGetBannerSuccess = true
                viewModelScope.launch {
                    _bannerState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _bannerState.value = Result.failure(Exception(msg))
                }

            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                isAllFailed()
            }
        })
    }

    fun getArticleList(page: Int, refresh: Boolean) {
        HomeRequest.getArticleList(rxLife, refresh, page,
            object : RequestListener<ArticleListBean> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: ArticleListBean) {
                    isGetArticleListSuccess = true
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

                override fun onFinish() {
                    isAllFailed()
                }
            })
    }

    fun getTopArticleList(refresh: Boolean) {
        HomeRequest.getTopArticleList(rxLife, refresh,
            object : RequestListener<List<ArticleBean>> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: List<ArticleBean>) {
                    isGetTopArticleListSuccess = true
                    viewModelScope.launch {
                        _topArticleState.value = Result.success(data)

                    }
                }

                override fun onFailed(code: Int, msg: String) {
                    viewModelScope.launch {
                        _topArticleState.value = Result.failure(Exception(msg))

                    }
                }

                override fun onError(handle: ExceptionHandle) {}

                override fun onFinish() {
                    isAllFailed()
                }
            })
    }

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(
            MainRequest.collectArticle(item.id,
                object : RequestListener<BaseBean> {

                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: BaseBean?) {
                        item.isCollect = true
                        if (!v.isChecked) v.toggle()
                        CollectionEvent.postCollectWithArticleId(item.id)
                    }

                    override fun onFailed(code: Int, msg: String) {
                        if (v.isChecked) v.toggle()
                    }

                    override fun onError(handle: ExceptionHandle) {}

                    override fun onFinish() {}
                })
        )
    }

    fun uncollect(item: ArticleBean, v: CollectView) {
        addToRxLife(
            MainRequest.uncollectArticle(item.id,
                object : RequestListener<BaseBean> {

                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: BaseBean) {
                        item.isCollect = false
                        if (v.isChecked) v.toggle()
                        CollectionEvent.postUnCollectWithArticleId(item.id)
                    }

                    override fun onFailed(code: Int, msg: String) {
                        if (!v.isChecked) v.toggle()
                    }

                    override fun onError(handle: ExceptionHandle) {}

                    override fun onFinish() {}
                })
        )
    }



}