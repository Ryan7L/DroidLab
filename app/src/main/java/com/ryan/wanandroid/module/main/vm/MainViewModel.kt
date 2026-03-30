package com.ryan.wanandroid.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.module.main.model.AdvertBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.ext.request
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppVersionResult(val data: Result<UpdateBean>, val isBeta: Boolean)
class MainViewModel : BaseViewModel() {


    private val _configState = MutableStateFlow<Result<ConfigBean>?>(null)

    private val _themeFoundEvent = MutableSharedFlow<Unit>()

    private val _adEvent = MutableSharedFlow<Result<AdvertBean>>()

    private val _readLaterEvent = MutableSharedFlow<Result<ReadLaterModel>>()

    val themeState = _configState.asStateFlow()

    val themeFoundEvent = _themeFoundEvent.asSharedFlow()

    val adEvent = _adEvent.asSharedFlow()

    val readLaterEvent = _readLaterEvent.asSharedFlow()

    private val _appVersionEvent = MutableSharedFlow<AppVersionResult>()

    val appVersionEvent = _appVersionEvent.asSharedFlow()


    private var mReadLaterExecutor: ReadLaterExecutor = ReadLaterExecutor()

    override fun onCleared() {
        mReadLaterExecutor.destroy()
        super.onCleared()
    }

    fun update() {
        request(rxLife!!) { MainRequest.update(rxLife, it) }.onSuccess {
                viewModelScope.launch {
                    _appVersionEvent.emit(AppVersionResult(Result.success(it), false))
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
                    _appVersionEvent.emit(AppVersionResult(Result.success(it), true))

                }
            }.onFailed {
                viewModelScope.launch {
                    _appVersionEvent.emit(AppVersionResult(Result.failure(Exception(it)), true))
                }
            }

    }

    fun getConfig() {

        request(rxLife!!) { MainRequest.getConfig(rxLife, it) }.onSuccess {
                viewModelScope.launch {
                    _configState.value = Result.success(it)
                }
                val oldTheme = ConfigUtils.getInstance().theme
                ConfigUtils.getInstance().setConfig(it)
                val newTheme = ConfigUtils.getInstance().theme
                if (oldTheme != newTheme) {
                    viewModelScope.launch {
                        _themeFoundEvent.emit(Unit)
                    }
                }
            }.onFailed {
                viewModelScope.launch {
                    _configState.value = Result.failure(Exception(it))
                }
            }
    }

    fun getAdvert() {
        request(rxLife!!) { MainRequest.getAdvert(rxLife, it) }.onSuccess {
                viewModelScope.launch {
                    _adEvent.emit(Result.success(it))
                }
            }.onFailed {
                viewModelScope.launch {
                    _adEvent.emit(Result.failure(Exception(it)))
                }
            }
    }

    fun getReadLaterArticle() {
        mReadLaterExecutor.findLately(1, { data ->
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