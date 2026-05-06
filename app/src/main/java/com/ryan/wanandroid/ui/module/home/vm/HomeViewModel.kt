package com.ryan.wanandroid.ui.module.home.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.ArticleDto
import com.ryan.wanandroid.model.dto.OfficialBannerDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.BannerModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.HomeRequest
import com.ryan.wanandroid.http.request.MainRequest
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

    private val _bannerState = MutableStateFlow<Result<List<BannerModel>>?>(null)

    private val _articleState = MutableStateFlow<Result<PageModel<ArticleModel>>?>(null)

    private val _topArticleState = MutableStateFlow<Result<List<ArticleModel>>?>(null)
    
    private val _bannerUiState = createUiStateFlow<List<BannerModel>?>()
    
    private val _articleUiState = createUiStateFlow<PageModel<ArticleModel>?>()
    
    private val _topArticleUiState = createUiStateFlow<List<ArticleModel>?>()
    
    private val _allRequestFailEvent = createEventChannel<Unit>()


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
        HomeRequest.getBanner(rxLife, object : RequestListener<List<OfficialBannerDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<OfficialBannerDto>) {
                isGetBannerSuccess = true
                viewModelScope.launch {
                    _bannerState.value = Result.success(data.map { it.toModel() })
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
            object : RequestListener<PageDto<ArticleDto>> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: PageDto<ArticleDto>) {
                    isGetArticleListSuccess = true
                    viewModelScope.launch {
                        _articleState.value = Result.success( data.toModel { it.toModel() })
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
            object : RequestListener<List<ArticleDto>> {

                override fun onStart() {}

                override fun onSuccess(code: Int, data: List<ArticleDto>) {
                    isGetTopArticleListSuccess = true
                    viewModelScope.launch {
                        _topArticleState.value = Result.success(data.map { it.toModel(true) })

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

    fun collect(item: ArticleModel, v: CollectView) {
        addToRxLife(
            MainRequest.collectArticle(item.id,
                object : RequestListener<BaseBean> {

                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: BaseBean?) {
                        item.collect = true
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

    fun uncollect(item: ArticleModel, v: CollectView) {
        addToRxLife(
            MainRequest.uncollectArticle(item.id,
                object : RequestListener<BaseBean> {

                    override fun onStart() {}

                    override fun onSuccess(code: Int, data: BaseBean?) {
                        item.collect = false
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