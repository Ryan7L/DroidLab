package com.ryan.wanandroid.module.home.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.home.model.HomeRequest
import com.ryan.wanandroid.module.home.model.HotKeyBean
import com.ryan.wanandroid.module.home.view.SearchHistoryView
import com.ryan.wanandroid.utils.SearchHistoryUtils
import com.ryan.wanandroid.utils.SettingUtils
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class SearchHistoryPresenter : BasePresenter<SearchHistoryView>() {

    private val mSearchHistoryUtils = SearchHistoryUtils.newInstance()

    fun getHotKeyList() {
        HomeRequest.getHotKeyList(rxLife, object : RequestListener<List<HotKeyBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<HotKeyBean>) {
                if (isAttach) baseView.getHotKeyListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getHotKeyListFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getHistory(): List<String> {
        return mSearchHistoryUtils.get()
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
}