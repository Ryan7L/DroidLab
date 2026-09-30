package com.ryan.wanandroid.feature.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.repository.DevRepo
import com.ryan.dev.domain.model.AdvertModel
import com.ryan.dev.domain.model.AppVersionModel
import com.ryan.dev.domain.model.HomeConfigModel
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.data.local.WanDb
import com.ryan.wanandroid.data.mapper.toModel
import com.ryan.wanandroid.data.repository.BookmarkRepository
import com.ryan.wanandroid.domain.model.BookmarkModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class MainViewModel() : BaseViewModel() {
    private val _adEvent = MutableSharedFlow<Result<AdvertModel>>()
    private val _readLaterEvent = MutableSharedFlow<Result<BookmarkModel>>()
    
    
    val adEvent = _adEvent.asSharedFlow()
    
    val readLaterEvent = _readLaterEvent.asSharedFlow()
    
    private val _appVersionEvent = MutableSharedFlow<Result<AppVersionModel>>()
    val appVersionEvent = _appVersionEvent.asSharedFlow()
    private val _appVersionBetaEvent = MutableSharedFlow<Result<AppVersionModel>>()
    val appVersionBetaEvent = _appVersionBetaEvent.asSharedFlow()
    
    private val _homeConfigEvent = MutableSharedFlow<Result<HomeConfigModel>>()
    val homeConfigState = _homeConfigEvent.asSharedFlow()
    
    private val _grayConfigEvent = MutableSharedFlow<Result<Boolean>>()
    
    val grayConfigState = _grayConfigEvent.asSharedFlow()
    
    private val bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())
    
    fun update() {
        viewModelScope.launch {
            _appVersionEvent.emit(DevRepo.getAppVersion().map { it.toModel() })
        }
    }
    
    fun betaUpdate() {
        viewModelScope.launch {
            _appVersionBetaEvent.emit(DevRepo.getAppVersion().map { it.toModel() })
        }
    }
    
    
    fun getHomePageConfig() {
        viewModelScope.launch {
            _homeConfigEvent.emit(DevRepo.getHomePageConfig().map { it.toModel() })
        }
    }
    
    fun getGrayConfig() {
        viewModelScope.launch {
            _grayConfigEvent.emit(DevRepo.getGrayConfig().map { it.enable })
        }
    }
    
    fun getAdvert() {
        
        viewModelScope.launch {
            _adEvent.emit(DevRepo.getAdvert().map { it.toModel() })
        }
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