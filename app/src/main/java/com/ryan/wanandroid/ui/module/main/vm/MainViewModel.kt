package com.ryan.wanandroid.ui.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.emitError
import com.ryan.droidlab.core.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.AdModel
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.model.model.ConfigModel
import com.ryan.wanandroid.oldModel.request.MainRequest
import com.ryan.wanandroid.repository.BookmarkRepo
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.ext.request
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppVersionResult(val data: Result<AppUpdateModel>, val isBeta: Boolean)
class MainViewModel : BaseViewModel() {
    
    
    private val _configState =
        createUiStateFlow<ConfigModel>()//MutableStateFlow<Result<ConfigDto>?>(null)
    
    private val _themeFoundEvent = MutableSharedFlow<Unit>()
    
    private val _adEvent = MutableSharedFlow<Result<AdModel>>()
    
    private val _readLaterEvent = MutableSharedFlow<Result<BookmarkEntity>>()
    
    val themeState = _configState.asStateFlow()
    
    val themeFoundEvent = _themeFoundEvent.asSharedFlow()
    
    val adEvent = _adEvent.asSharedFlow()
    
    val readLaterEvent = _readLaterEvent.asSharedFlow()
    
    private val _appVersionEvent = MutableSharedFlow<AppVersionResult>()
    
    val appVersionEvent = _appVersionEvent.asSharedFlow()
    
    
    private val bookmarkRepo = BookmarkRepo()
    
    
    fun update() {
        request(rxLife!!) { MainRequest.update(rxLife, it) }.onSuccess {
            viewModelScope.launch {
                _appVersionEvent.emit(AppVersionResult(Result.success(it.toModel()), false))
            }
        }.onFailed {
            viewModelScope.launch {
                _appVersionEvent.emit(AppVersionResult(Result.failure(Exception(it)), false))
            }
        }
        
    }
    
    fun betaUpdate() {
        request(rxLife!!) { MainRequest.betaUpdate(rxLife, it) }.onSuccess {
            viewModelScope.launch {
                _appVersionEvent.emit(AppVersionResult(Result.success(it.toModel()), true))
                
            }
        }.onFailed {
            viewModelScope.launch {
                _appVersionEvent.emit(AppVersionResult(Result.failure(Exception(it)), true))
            }
        }
        
    }
    
    fun getConfig() {
        
        request(rxLife!!) { MainRequest.getConfig(rxLife, it) }.onSuccess {
            val model = it.toModel()
            viewModelScope.launch {
                _configState.emitSuccess(model)
            }
            val oldTheme = ConfigUtils.getInstance().theme
            ConfigUtils.getInstance().setConfig(model)
            val newTheme = ConfigUtils.getInstance().theme
            if (oldTheme != newTheme) {
                viewModelScope.launch {
                    _themeFoundEvent.emit(Unit)
                }
            }
        }.onFailed {
            viewModelScope.launch {
                _configState.emitError(it)
            }
        }
    }
    
    fun getAdvert() {
        request(rxLife!!) { MainRequest.getAdvert(rxLife, it) }.onSuccess {
            viewModelScope.launch {
                _adEvent.emit(Result.success(it.toModel()))
            }
        }.onFailed {
            viewModelScope.launch {
                _adEvent.emit(Result.failure(Exception(it)))
            }
        }
    }
    
    fun getReadLaterArticle() {
        viewModelScope.launch {
            bookmarkRepo.getRecentBookmarks(1).onSuccess {
                if (it.isNotEmpty()) {
                    _readLaterEvent.emit(Result.success(it[0]))
                } else {
                    _readLaterEvent.emit(Result.failure(Exception()))
                }
            }.onFailure {
                _readLaterEvent.emit(Result.failure(Exception()))
            }
        }
        
    }
    
}