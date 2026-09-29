package com.ryan.wanandroid.feature.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.domain.model.AppVersionModel
import com.ryan.dev.utils.GrayFilterManager
import com.ryan.dev.utils.ThemeManager
import com.ryan.dev.utils.ThemeSkin
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.data.local.WanDb
import com.ryan.wanandroid.data.mapper.toModel
import com.ryan.wanandroid.data.repository.BookmarkRepository
import com.ryan.wanandroid.data.repository.MainRepository
import com.ryan.wanandroid.domain.model.BookmarkModel
import com.ryan.wanandroid.domain.model.ThemeConfig
import com.ryan.wanandroid.domain.model.ThemeConfigModel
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
    
    private val _themeConfigState = MutableSharedFlow<Result<ThemeConfigModel>>()
    val themeConfigState = _themeConfigState.asSharedFlow()
    
    private val bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())
    
    fun update() {
        viewModelScope.launch {
//            _appVersionEvent.emit(mainRepo.getAppVersion().map { it.toModel() })
        }
    }
    
    fun betaUpdate() {
        viewModelScope.launch {
//            _appVersionBetaEvent.emit(mainRepo.getAppVersionBetaIfEligible().map { it.toModel() })
        }
    }
    
    fun getConfig() {
//        viewModelScope.launch {
//            val result = mainRepo.getThemeConfig()
//            _themeConfigState.emit(result.map { it.toModel() })
//            if (result.isSuccess) {
//                val model = result.getOrNull()?.toModel() ?: ThemeConfigModel.DEFAULT
//                ThemeConfig.current = model
//
//                // 置灰（清明/公祭日）
//                if (model.enableAtNow && model.grayEnable) GrayFilterManager.enable()
//                else GrayFilterManager.disable()
//
//                // 皮肤（setter 内部自动 persist + 图标标记 + recreateAll）
//                val targetSkin = if (model.enableAtNow) ThemeSkin.fromCode(model.theme) else ThemeSkin.DEFAULT
//                ThemeManager.themeSkin = targetSkin
//            }
//        }
    }
    
    fun getAdvert() {
//        MainRequest.getAdvert(rxLife, object : RequestCallback<AdvertBean>() {
//            override fun onSuccess(code: Int, data: AdvertBean) {
//                viewModelScope.launch {
//                    _adEvent.emit(Result.success(data))
//                }
//            }
//
//            override fun onFailed(code: Int, msg: String) {
//                viewModelScope.launch {
//                    _adEvent.emit(Result.failure(Exception(msg)))
//                }
//            }
//        })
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