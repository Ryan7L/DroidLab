package com.ryan.wanandroid.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.data.mapper.toModel
import com.ryan.devdroid.data.repository.MainRepository
import com.ryan.devdroid.domain.model.AppVersionModel
import com.ryan.devdroid.domain.model.ThemeMode
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.model.AdvertBean
import com.ryan.wanandroid.model.MainRequest
import com.ryan.wanandroid.utils.ConfigUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class MainViewModel(private val mainRepo: MainRepository) : BaseViewModel() {
    private val _adEvent = MutableSharedFlow<Result<AdvertBean>>()
    private val _readLaterEvent = MutableSharedFlow<Result<ReadLaterModel>>()
    
    
    val adEvent = _adEvent.asSharedFlow()
    
    val readLaterEvent = _readLaterEvent.asSharedFlow()
    
    private val _appVersionEvent = MutableSharedFlow<Result<AppVersionModel>>()
    val appVersionEvent = _appVersionEvent.asSharedFlow()
    private val _appVersionBetaEvent = MutableSharedFlow<Result<AppVersionModel>>()
    val appVersionBetaEvent = _appVersionBetaEvent.asSharedFlow()
    
    private val _themeConfigState = MutableSharedFlow<Result<ThemeMode>>()
    val themeConfigState = _themeConfigState.asSharedFlow()
    
    
    private val _themeChangedEvent = MutableSharedFlow<Unit>()
    val themeChangedEvent = _themeChangedEvent.asSharedFlow()
    private var mReadLaterExecutor: ReadLaterExecutor = ReadLaterExecutor()
    
    override fun onCleared() {
        mReadLaterExecutor.destroy()
        super.onCleared()
    }
    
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
                val oldTheme = ConfigUtils.getInstance().theme
                ConfigUtils.getInstance().setConfig(result.getOrNull()?.toModel())
                val newTheme = ConfigUtils.getInstance().theme
                if (oldTheme != newTheme) {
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
        mReadLaterExecutor?.findLately(1, { data ->
            if (data.isNotEmpty()) {
                viewModelScope.launch {
                    _readLaterEvent.emit(Result.success(data[0]))
                }
            } else {
                viewModelScope.launch {
                    _readLaterEvent.emit(Result.failure(Exception()))
                }
            }
        }, {
            viewModelScope.launch {
                _readLaterEvent.emit(Result.failure(Exception()))
            }
        })
    }
    
}