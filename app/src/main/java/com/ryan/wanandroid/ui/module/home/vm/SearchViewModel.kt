package com.ryan.wanandroid.ui.module.home.vm

import androidx.annotation.IntRange
import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.request.HomeRequest
import com.ryan.wanandroid.oldModel.bean.HotKeyBean
import com.ryan.wanandroid.oldModel.bean.PageBean
import com.ryan.wanandroid.oldModel.model.ArticleBean
import com.ryan.wanandroid.oldModel.request.MainRequest
import com.ryan.wanandroid.utils.SearchHistoryUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class SearchViewModel: BaseViewModel() {

    private val _hotKeyState = MutableStateFlow<Result<List<String>>?>(null)


    private val _articleState = MutableStateFlow<Result<PageBean<ArticleBean>>?>(null)

    val hotkeyState = _hotKeyState.asStateFlow()

    val articleState = _articleState.asStateFlow()
    private val mSearchHistoryUtils = SearchHistoryUtils.newInstance()

    fun getHotKeyList() {
        HomeRequest.getHotKeyList(rxLife, object : RequestListener<List<HotKeyBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<HotKeyBean>) {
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
        HomeRequest.search(rxLife, page, key, object : RequestListener<PageBean<ArticleBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: PageBean<ArticleBean>) {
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

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.isCollect = true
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

    fun unCollect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {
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
        }))
    }
}