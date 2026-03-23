package com.ryan.wanandroid.module.main.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.view.ShareArticleView
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/10/12
 * GitHub: https://github.com/goweii
 */
class ShareArticlePresenter : BasePresenter<ShareArticleView>() {

    fun shareArticle(title: String, link: String) {
        addToRxLife(MainRequest.shareArticle(title, link, object : RequestListener<BaseBean> {
            override fun onStart() {
                showLoadingDialog()
            }

            override fun onSuccess(code: Int, data: BaseBean) {
                ArticleShareEvent().post()
                if (isAttach) baseView.shareArticleSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.shareArticleFailed(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                dismissLoadingDialog()
            }
        }))
    }
}