package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.CollectionLinkBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.CollectionLinkView
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class CollectionLinkPresenter : BasePresenter<CollectionLinkView>() {

    fun getCollectLinkListCache() {
        MineRequest.getCollectLinkListCache(object : RequestListener<List<CollectionLinkBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<CollectionLinkBean>) {
                if (isAttach) baseView.getCollectLinkListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getCollectLinkList(refresh: Boolean) {
        MineRequest.getCollectLinkList(rxLife, refresh, object : RequestListener<List<CollectionLinkBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<CollectionLinkBean>) {
                if (isAttach) baseView.getCollectLinkListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getCollectLinkListFailed(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun updateCollectLinkList() {
        MineRequest.updateCollectLinkList(rxLife)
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
        addToRxLife(MineRequest.updateCollectLink(item.id, item.name, item.link, object : RequestListener<CollectionLinkBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: CollectionLinkBean) {
                if (isAttach) baseView.updateCollectLinkSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                ToastMaker.showShort(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }
}