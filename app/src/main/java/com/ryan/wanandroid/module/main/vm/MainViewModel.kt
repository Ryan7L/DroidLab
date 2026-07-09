package com.ryan.wanandroid.module.main.vm

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.utils.AppContextHolder
import com.ryan.devdroid.common.utils.AppManager
import com.ryan.devdroid.common.utils.ThemeManager
import com.ryan.devdroid.data.local.WanDb
import com.ryan.devdroid.data.mapper.toModel
import com.ryan.devdroid.data.repository.BookmarkRepository
import com.ryan.devdroid.data.repository.MainRepository
import com.ryan.devdroid.domain.model.AppVersionModel
import com.ryan.devdroid.domain.model.BookmarkModel
import com.ryan.devdroid.domain.model.ThemeModel
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.model.AdvertBean
import com.ryan.wanandroid.model.MainRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class MainViewModel(private val mainRepo: MainRepository) : BaseViewModel() {
    private val _adEvent = MutableSharedFlow<Result<AdvertBean>>()
    private val _readLaterEvent = MutableSharedFlow<Result<BookmarkModel>>()
    
    
    val adEvent = _adEvent.asSharedFlow()
    
    val readLaterEvent = _readLaterEvent.asSharedFlow()
    
    private val _appVersionEvent = MutableSharedFlow<Result<AppVersionModel>>()
    val appVersionEvent = _appVersionEvent.asSharedFlow()
    private val _appVersionBetaEvent = MutableSharedFlow<Result<AppVersionModel>>()
    val appVersionBetaEvent = _appVersionBetaEvent.asSharedFlow()
    
    private val _themeConfigState = MutableSharedFlow<Result<ThemeModel>>()
    val themeConfigState = _themeConfigState.asSharedFlow()
    
    
    private val _themeChangedEvent = MutableSharedFlow<Unit>()
    val themeChangedEvent = _themeChangedEvent.asSharedFlow()
    
    private val bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())
    
    fun update() {
        viewModelScope.launch {
            _appVersionEvent.emit(mainRepo.getAppVersion().map { it.toModel() })
        }
    }
    
    fun betaUpdate() {
        viewModelScope.launch {
            _appVersionBetaEvent.emit(mainRepo.getAppVersionBetaIfEligible().map { it.toModel() })
        }
    }
    
    fun getConfig() {
        
        viewModelScope.launch {
            val result = mainRepo.getThemeConfig()
            _themeConfigState.emit(result.map { it.toModel() })
            if (result.isSuccess) {
                val oldTheme = ThemeManager.getThemeStyleId()
                ThemeManager.themeModel = result.getOrNull()?.toModel("red",true) ?: ThemeModel.DEFAULT
                val newTheme = ThemeManager.getThemeStyleId()
                if (oldTheme != newTheme) {
                    ThemeManager.requestLauncherIconUpdate()
                    viewModelScope.launch {
                        _themeChangedEvent.emit(Unit)
                    }
                }
            }
        }
    }
    
    fun getAdvert() {
        MainRequest.getAdvert(rxLife, object : RequestCallback<AdvertBean>() {
            override fun onSuccess(code: Int, data: AdvertBean) {
                viewModelScope.launch {
                    _adEvent.emit(Result.success(data))
                }
            }
            
            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _adEvent.emit(Result.failure(Exception(msg)))
                }
            }
        })
    }
    
    fun getReadLaterArticle() {
        viewModelScope.launch {
            bookmarkRepo.getLatest(1).onSuccess {
                if (it.isNotEmpty()) {
                    viewModelScope.launch {
                        _readLaterEvent.emit(Result.success(it[0].toModel()))
                    }
                } else {
                    viewModelScope.launch {
                        _readLaterEvent.emit(Result.failure(Exception()))
                    }
                }
            }.onFailure {
                viewModelScope.launch {
                    _readLaterEvent.emit(Result.failure(Exception()))
                }
            }
        }
        
    }
    
}