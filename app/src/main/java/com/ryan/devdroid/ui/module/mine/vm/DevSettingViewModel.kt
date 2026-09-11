package com.ryan.devdroid.ui.module.mine.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.ext.cacheDirectory
import com.ryan.wanandroid.common.ext.clearCacheDir
import com.ryan.wanandroid.common.ext.getCacheDirSize
import com.ryan.wanandroid.common.ext.getCacheSize
import com.ryan.wanandroid.common.utils.AppContextHolder
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DevSettingViewModel: ViewModel() {
    private val _logoutEvent = MutableSharedFlow<Result<Unit>>()
    
    private val _cache = MutableStateFlow(0L)
    
    val logoutEvent = _logoutEvent.asSharedFlow()
    
    val cache = _cache.asStateFlow()
    
    //TODO:后续处理
    fun logout(){
    
    }
    
    fun getCacheSize(){
        viewModelScope.launch {
            _cache.value = AppContextHolder.applicationContext.getCacheSize()
        }
    }
    
    fun clearCache(){
        viewModelScope.launch {
            AppContextHolder.applicationContext.clearCacheDir()
        }
    }
}