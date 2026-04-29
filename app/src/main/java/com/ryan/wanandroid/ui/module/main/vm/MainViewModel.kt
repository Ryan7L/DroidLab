package com.ryan.wanandroid.ui.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.UiEvent
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.datasource.remote.api.ApiManager
import com.ryan.wanandroid.http.request.MainRequest
import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.model.model.DynamicThemeConfigModel
import com.ryan.wanandroid.model.model.SplashAdModel
import com.ryan.wanandroid.repository.BookmarkRepo
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.ext.request
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppUpdateResult(val data: Result<AppUpdateModel>, val isBeta: Boolean)
class MainViewModel() : BaseViewModel() {
    
    
    /**
     * 动态主题配置状态
     */
    private val _dynamicThemeConfigUiState = createUiStateFlow<DynamicThemeConfigModel>()
    
    /**
     * 主题切换事件
     */
    private val _themeChangeEvent = createEventChannel<Unit>()//MutableSharedFlow<Unit>()
    
    /**
     * 开屏广告事件
     */
    private val _splashAdEvent = createEventChannel<SplashAdModel>()//MutableSharedFlow<Result<SplashAdModel>>()
    
    /**
     * 书签事件
     */
    private val _bookmarkEvent = createEventChannel<BookmarkEntity>()//MutableSharedFlow<Result<BookmarkEntity>>()
    
    val dynamicThemeConfigUiState = _dynamicThemeConfigUiState.asStateFlow()
    
    val themeChangeEvent = _themeChangeEvent.asEventFlow()
    
    val splashAdEvent = _splashAdEvent.asEventFlow()
    
    val bookmarkEvent = _bookmarkEvent.asEventFlow()
    
    private val _appUpdateEvent = createEventChannel<AppUpdateModel>()//MutableSharedFlow<AppUpdateResult>()
    
    val appUpdateEvent = _appUpdateEvent.asEventFlow()
    
    
    private val bookmarkRepo = BookmarkRepo()
    
    
    fun update() {
        request{ MainRequest.update(rxLife, it) }.onSuccess {
            viewModelScope.launch {
                _appUpdateEvent.send(UiEvent.Success(it.toModel(),"false"))
//                _appUpdateEvent.emit(AppUpdateResult(Result.success(it.toModel()), false))
            }
        }.onFailed {
            viewModelScope.launch {
                _appUpdateEvent.send(UiEvent.Failure(it,-1,"false"))
                
//                _appUpdateEvent.emit(AppUpdateResult(Result.failure(Exception(it)), false))
            }
        }
        
    }
    
    fun betaUpdate() {
        request { MainRequest.betaUpdate(rxLife, it) }.onSuccess {
            viewModelScope.launch {
                _appUpdateEvent.send(UiEvent.Success(it.toModel(),"true"))
                
//                _appUpdateEvent.emit(AppUpdateResult(Result.success(it.toModel()), true))
                
            }
        }.onFailed {
            viewModelScope.launch {
                _appUpdateEvent.send(UiEvent.Failure(it,-1,"true"))
                
//                _appUpdateEvent.emit(AppUpdateResult(Result.failure(Exception(it)), true))
            }
        }
        
    }
    
    fun getConfig() {
        
        request{ MainRequest.getConfig(rxLife, it) }.onSuccess {
            val model = it.toModel()
            viewModelScope.launch {
                _dynamicThemeConfigUiState.emitSuccess(model)
            }
            val oldTheme = ConfigUtils.getInstance().theme
            ConfigUtils.getInstance().setConfig(model)
            val newTheme = ConfigUtils.getInstance().theme
            if (oldTheme != newTheme) {
                viewModelScope.launch {
                    _themeChangeEvent.send(UiEvent.Success(Unit))
//                    _themeChangeEvent.emit(Unit)
                }
            }
        }.onFailed {
            viewModelScope.launch {
                _dynamicThemeConfigUiState.emitError(it)
            }
        }
    }
    
    fun getAdvert() {
        request { MainRequest.getAdvert(rxLife, it) }.onSuccess {
            viewModelScope.launch {
                _splashAdEvent.send(UiEvent.Success(it.toModel()))
//                _splashAdEvent.emit(Result.success(it.toModel()))
            }
        }.onFailed {
            viewModelScope.launch {
                _splashAdEvent.send(UiEvent.Failure())
            }
        }
    }
    
    fun getReadLaterArticle() {
        viewModelScope.launch {
            bookmarkRepo.getRecentBookmarks(1).onSuccess {
                if (it.isNotEmpty()) {
                    _bookmarkEvent.send(UiEvent.Success(it[0]))
//                    _bookmarkEvent.emit(Result.success(it[0]))
                } else {
                    _bookmarkEvent.send(UiEvent.Failure())
//                    _bookmarkEvent.emit(Result.failure(Exception()))
                }
            }.onFailure {
                _bookmarkEvent.send(UiEvent.Failure())
                
//                _bookmarkEvent.emit(Result.failure(Exception()))
            }
        }
        
    }
    
}