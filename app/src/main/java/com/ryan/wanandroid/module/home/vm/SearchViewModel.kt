package com.ryan.wanandroid.module.home.vm

import androidx.annotation.IntRange
import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.home.model.HomeRequest
import com.ryan.wanandroid.module.home.model.HotKeyBean
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.utils.SearchHistoryUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.devdroid.common.widget.CollectView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class SearchViewModel: BaseViewModel() {

    private val _hotKeyState = MutableStateFlow<Result<List<HotKeyBean>>?>(null)


    private val _articleState = MutableStateFlow<Result<ArticleListBean>?>(null)

    val hotkeyState = _hotKeyState.asStateFlow()

    val articleState = _articleState.asStateFlow()
    private val mSearchHistoryUtils = SearchHistoryUtils.newInstance()

    fun getHotKeyList() {
        HomeRequest.getHotKeyList(rxLife, object : RequestListener<List<HotKeyBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<HotKeyBean>) {
                viewModelScope.launch {
                    _hotKeyState.value = Result.success(data)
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
        val max = SettingUtils.getInstance().getSearchHistoryMaxCount()
        val saves = if (list != null && list.size > max) {
            list.subList(0, max - 1)
        } else {
            list
        }
        mSearchHistoryUtils.save(saves)
    }

    fun search(@IntRange(from = 0) page: Int, key: String) {
        HomeRequest.search(rxLife, page, key, object : RequestListener<ArticleListBean> {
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

    fun collect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.collectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.setCollect(true)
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

    fun uncollect(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                item.setCollect(false)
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