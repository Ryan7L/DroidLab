package com.ryan.wanandroid.ui.module.home.vm

import androidx.annotation.IntRange
import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.ArticleDto
import com.ryan.wanandroid.model.dto.HotKeyDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.HomeRequest
import com.ryan.wanandroid.http.request.MainRequest
import com.ryan.wanandroid.utils.SearchHistoryUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.devdroid.common.ui.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class SearchViewModel: BaseViewModel() {

    private val _hotKeyState = MutableStateFlow<Result<List<String>>?>(null)


    private val _articleState = MutableStateFlow<Result<PageModel<ArticleModel>>?>(null)

    val hotkeyState = _hotKeyState.asStateFlow()

    val articleState = _articleState.asStateFlow()
    private val mSearchHistoryUtils = SearchHistoryUtils.newInstance()

    fun getHotKeyList() {
        HomeRequest.getHotKeyList(rxLife, object : RequestListener<List<HotKeyDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<HotKeyDto>) {
                viewModelScope.launch {
                    _hotKeyState.value = Result.success(data.map { it.name })
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _hotKeyState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getHistory(): List<String> {
        return mSearchHistoryUtils.get() ?: emptyList()
    }

    fun saveHistory(list: List<String>?) {
        val max = SettingUtils.getInstance().searchHistoryMaxCount
        val saves = if (list != null && list.size > max) {
            list.subList(0, max - 1)
        } else {
            list
        }
        mSearchHistoryUtils.save(saves)
    }

    fun search(@IntRange(from = 0) page: Int, key: String) {
        HomeRequest.search(rxLife, page, key, object : RequestListener<PageDto<ArticleDto>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: PageDto<ArticleDto>) {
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

    fun collect(item: ArticleModel, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.collect = true
                if (!v.isChecked) v.toggle()
                CollectionEvent.postCollectWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (v.isChecked) v.toggle()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun unCollect(item: ArticleModel, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.collect = false
                if (v.isChecked) v.toggle()
                CollectionEvent.postUnCollectWithArticleId(item.id)
            }

            override fun onFailed(code: Int, msg: String) {
                if (!v.isChecked) v.toggle()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }
}