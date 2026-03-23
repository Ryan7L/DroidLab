package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.file.CacheUtils
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.SettingView
import io.reactivex.Observable
import io.reactivex.Observer
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
class SettingPresenter : BasePresenter<SettingView>() {

    fun logout() {
        addToRxLife(MineRequest.logout(object : RequestListener<BaseBean> {
            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: BaseBean) {
                if (isAttach) baseView.logoutSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.logoutFailed(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                dismissLoadingBar()
            }
        }))
    }

    fun getCacheSize() {
        Observable.create<String> { emitter ->
            val size = CacheUtils.getTotalCacheSize()
            if (!emitter.isDisposed) emitter.onNext(size)
        }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(object : Observer<String> {
                override fun onSubscribe(d: Disposable) {
                    addToRxLife(d)
                }
                override fun onNext(size: String) {
                    if (isAttach) baseView.getCacheSizeSuccess(size)
                }
                override fun onError(e: Throwable) {}
                override fun onComplete() {}
            })
    }

    fun clearCache() {
        Observable.create<String> { emitter ->
            CacheUtils.clearAllCache()
            val size = CacheUtils.getTotalCacheSize()
            WanCache.getInstance().openDiskLruCache()
            if (!emitter.isDisposed) emitter.onNext(size)
        }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(object : Observer<String> {
                override fun onSubscribe(d: Disposable) {
                    addToRxLife(d)
                }
                override fun onNext(size: String) {
                    if (isAttach) baseView.getCacheSizeSuccess(size)
                }
                override fun onError(e: Throwable) {}
                override fun onComplete() {}
            })
    }
}