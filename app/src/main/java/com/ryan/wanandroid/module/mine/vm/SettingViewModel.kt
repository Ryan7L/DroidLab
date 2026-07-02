package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.ext.clearCacheDir
import com.ryan.devdroid.common.ext.getCacheDirSize
import com.ryan.devdroid.common.utils.AppContextHolder
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.module.mine.model.MineRequest
import io.reactivex.Observable
import io.reactivex.Observer
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

class SettingViewModel: BaseViewModel() {

    private val _logoutEvent = MutableSharedFlow<Result<Int>>()

    private val _cacheSizeState = MutableStateFlow("0kb")

    val logoutEvent = _logoutEvent.asSharedFlow()

    val cacheSizeState = _cacheSizeState.asStateFlow()

    fun logout() {
        addToRxLife(MineRequest.logout(object : RequestListener<BaseBean> {
            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: BaseBean?) {
                viewModelScope.launch {
                    _logoutEvent.emit(Result.success(0))
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _logoutEvent.emit(Result.failure(Exception(msg)))
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                dismissLoadingBar()
            }
        }))
    }

    fun getCacheSize() {
        Observable.create<String> { emitter ->
            val size = AppContextHolder.applicationContext.getCacheDirSize()
            if (!emitter.isDisposed) emitter.onNext(size)
        }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(object : Observer<String> {
                override fun onSubscribe(d: Disposable) {
                    addToRxLife(d)
                }
                override fun onNext(size: String) {
                    viewModelScope.launch {
                        _cacheSizeState.value = size
                    }
                }
                override fun onError(e: Throwable) {}
                override fun onComplete() {}
            })
    }

    fun clearCache() {
        Observable.create<String> { emitter ->
            AppContextHolder.applicationContext.clearCacheDir()
            val size = AppContextHolder.applicationContext.getCacheDirSize()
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
                    viewModelScope.launch {
                        _cacheSizeState.value = size
                    }
                }
                override fun onError(e: Throwable) {}
                override fun onComplete() {}
            })
    }



}