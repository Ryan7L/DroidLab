package com.ryan.wanandroid.module.main.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.AdvertBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.module.main.view.MainView
import com.ryan.wanandroid.utils.ConfigUtils
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
class MainPresenter : BasePresenter<MainView>() {

    private var mReadLaterExecutor: ReadLaterExecutor? = null

    override fun attach(baseView: MainView) {
        super.attach(baseView)
        mReadLaterExecutor = ReadLaterExecutor()
    }

    override fun detach() {
        mReadLaterExecutor?.destroy()
        super.detach()
    }

    fun update() {
        MainRequest.update(rxLife, object : RequestCallback<UpdateBean>() {
            override fun onSuccess(code: Int, data: UpdateBean) {
                if (isAttach) baseView.updateSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.updateFailed(code, msg)
            }
        })
    }

    fun betaUpdate() {
        MainRequest.betaUpdate(rxLife, object : RequestCallback<UpdateBean>() {
            override fun onSuccess(code: Int, data: UpdateBean) {
                if (isAttach) baseView.betaUpdateSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.betaUpdateFailed(code, msg)
            }
        })
    }

    fun getConfig() {
        MainRequest.getConfig(rxLife, object : RequestListener<ConfigBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ConfigBean) {
                if (isAttach) baseView.getConfigSuccess(data)
                val oldTheme = ConfigUtils.getInstance().getTheme()
                ConfigUtils.getInstance().setConfig(data)
                val newTheme = ConfigUtils.getInstance().getTheme()
                if (oldTheme != newTheme) {
                    if (isAttach) baseView.newThemeFounded()
                }
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getConfigFailed(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getAdvert() {
        MainRequest.getAdvert(rxLife, object : RequestCallback<AdvertBean>() {
            override fun onSuccess(code: Int, data: AdvertBean) {
                if (isAttach) baseView.getAdvertSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getAdvertFailed(code, msg)
            }
        })
    }

    fun getReadLaterArticle() {
        mReadLaterExecutor?.findLately(1,
            { data ->
                if (data.isNotEmpty()) {
                    if (isAttach) baseView.getReadLaterArticleSuccess(data[0])
                } else {
                    if (isAttach) baseView.getReadLaterArticleFailed()
                }
            },
            { if (isAttach) baseView.getReadLaterArticleFailed() }
        )
    }
}