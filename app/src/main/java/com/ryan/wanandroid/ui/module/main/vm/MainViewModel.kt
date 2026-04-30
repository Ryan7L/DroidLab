package com.ryan.wanandroid.ui.module.main.vm

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.UiEvent
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccess
import com.ryan.droidlab.core.base.mvvm.vm.requestAsEvent
import com.ryan.wanandroid.http.request.MainRequest
import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.model.model.DynamicThemeConfigModel
import com.ryan.wanandroid.model.model.SplashAdModel
import com.ryan.wanandroid.repository.BookmarkRepo
import com.ryan.wanandroid.repository.DeveloperRepository
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.ext.request
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class MainViewModel() : BaseViewModel() {
    
    
    /**
     * 动态主题配置状态
     */
    private val _dynamicThemeConfigEvent = createEventChannel<DynamicThemeConfigModel?>()
    

    
    /**
     * 开屏广告事件
     */
    private val _splashAdEvent = createEventChannel<SplashAdModel?>()
    
    /**
     * 书签事件
     */
    private val _bookmarkEvent = createEventChannel<BookmarkEntity?>()
    
    val dynamicThemeConfigEvent = _dynamicThemeConfigEvent.receiveAsFlow()
    
    
    val splashAdEvent = _splashAdEvent.asEventFlow()
    
    val bookmarkEvent = _bookmarkEvent.asEventFlow()
    
    private val _appUpdateEvent = createEventChannel<AppUpdateModel?>()
    
    val appUpdateEvent = _appUpdateEvent.asEventFlow()
    
    
    private val bookmarkRepo = BookmarkRepo()
    
    
    fun update() {
        requestAsEvent(_appUpdateEvent, tag = "false", onSuccess = {
            Log.d("TAG", "update: $it")
        }, onError = {
            Log.d("TAG", "update: ${it.message}")
        }) {
            DeveloperRepository().getAppUpdateInfo()
        }
    }
    
    fun betaUpdate() {
        requestAsEvent(_appUpdateEvent, tag = "true", onSuccess = {
            Log.d("TAG", "update: $it")
        }, onError = {
            Log.d("TAG", "update: ${it.message}")
        }) {
            DeveloperRepository().getBetaAppVersionInfo()
        }
        
    }
    
    fun getConfig(isDebug: Boolean?) {

        requestAsEvent(_dynamicThemeConfigEvent){
            DeveloperRepository().getConfig(isDebug)
        }
        
    }
    
    fun getAdvert(isDebug: Boolean?) {
        requestAsEvent(_splashAdEvent) {
            DeveloperRepository().getSplashAd(isDebug)
        }
    }
    
    fun getReadLaterArticle() {
        viewModelScope.launch {
            bookmarkRepo.getRecentBookmarks(1).onSuccess {
                if (it.isNotEmpty()) {
                    _bookmarkEvent.send(UiEvent.Success(it[0]))
                } else {
                    _bookmarkEvent.send(UiEvent.Failure())
                }
            }.onFailure {
                _bookmarkEvent.send(UiEvent.Failure())
            }
        }
        
    }
    
}