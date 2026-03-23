package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.CollectionArticleView
import com.ryan.wanandroid.widget.CollectView
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class CollectionArticlePresenter : BasePresenter<CollectionArticleView>() {

    fun getCollectArticleListCache(page: Int) {
        MineRequest.getCollectArticleListCache(page, object : RequestListener<ArticleListBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ArticleListBean) {
                if (isAttach) baseView.getCollectArticleListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getCollectArticleList(page: Int, refresh: Boolean) {
        MineRequest.getCollectArticleList(rxLife, refresh, page, object : RequestListener<ArticleListBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ArticleListBean) {
                if (isAttach) baseView.getCollectArticleListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getCollectArticleListFailed(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun updateCollectArticleList(page: Int) {
        MineRequest.updateCollectArticleList(rxLife, page)
    }

    fun uncollectArticle(item: ArticleBean, v: CollectView) {
        addToRxLife(MainRequest.uncollectArticle(item.id, item.originId, object : RequestListener<BaseBean> {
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
        }))
    }
}