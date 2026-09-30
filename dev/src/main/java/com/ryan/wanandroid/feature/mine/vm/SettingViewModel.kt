package com.ryan.wanandroid.feature.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.common.base.BaseViewModel
import com.ryan.dev.common.base.eventSource
import com.ryan.wanandroid.feature.login.LogoutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingViewModel : BaseViewModel() {
    
    /** 退出登录结果：成功即本地会话已清理。 */
    val logoutEvent = eventSource<Result<Unit>>()
    
    private val _cacheSizeState = MutableStateFlow("0kb")
    val cacheSizeState = _cacheSizeState.asStateFlow()
    
    fun logout() {
        viewModelScope.launch {
            logoutEvent.send(LogoutUseCase.logout())
        }
    }
    
    fun getCacheSize() {
//        Observable.create<String> { emitter ->
//            val size = AppManager.app.getCacheDirSize()
//            if (!emitter.isDisposed) emitter.onNext(size)
//        }
//            .subscribeOn(Schedulers.io())
//            .observeOn(AndroidSchedulers.mainThread())
//            .subscribe(object : Observer<String> {
//                override fun onSubscribe(d: Disposable) {
//                    addToRxLife(d)
//                }
//                override fun onNext(size: String) {
//                    viewModelScope.launch {
//                        _cacheSizeState.value = size
//                    }
//                }
//                override fun onError(e: Throwable) {}
//                override fun onComplete() {}
//            })
    }
    
    fun clearCache() {
//        Observable.create<String> { emitter ->
//            AppManager.app.clearCacheDir()
//            val size = AppManager.app.getCacheDirSize()
//            WanCache.getInstance().openDiskLruCache()
//            if (!emitter.isDisposed) emitter.onNext(size)
//        }
//            .subscribeOn(Schedulers.io())
//            .observeOn(AndroidSchedulers.mainThread())
//            .subscribe(object : Observer<String> {
//                override fun onSubscribe(d: Disposable) {
//                    addToRxLife(d)
//                }
//                override fun onNext(size: String) {
//                    viewModelScope.launch {
//                        _cacheSizeState.value = size
//                    }
//                }
//                override fun onError(e: Throwable) {}
//                override fun onComplete() {}
//            })
    }
}
