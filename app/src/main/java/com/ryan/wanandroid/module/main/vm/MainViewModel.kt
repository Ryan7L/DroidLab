package com.ryan.wanandroid.module.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.AdvertBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.utils.ConfigUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class MainViewModel : BaseViewModel() {

    private val _updateEvent = MutableSharedFlow<Result<UpdateBean>>()

    private val _betaUpdateEvent = MutableSharedFlow<Result<UpdateBean>>()

    private val _configState = MutableStateFlow<Result<ConfigBean>?>(null)

    private val _themeFoundEvent = MutableSharedFlow<Unit>()

    private val _adEvent = MutableSharedFlow<Result<AdvertBean>>()

    private val _readLaterEvent = MutableSharedFlow<Result<ReadLaterModel>>()
    val updateEvent = _updateEvent.asSharedFlow()

    val betaUpdateEvent = _betaUpdateEvent.asSharedFlow()

    val configState = _configState.asStateFlow()

    val themeFoundEvent = _themeFoundEvent.asSharedFlow()

    val adEvent = _adEvent.asSharedFlow()

    val readLaterEvent = _readLaterEvent.asSharedFlow()


    private var mReadLaterExecutor: ReadLaterExecutor = ReadLaterExecutor()

    override fun onCleared() {
        mReadLaterExecutor.destroy()
        super.onCleared()
    }
    fun update() {
        MainRequest.update(rxLife, object : RequestCallback<UpdateBean>() {
            override fun onSuccess(code: Int, data: UpdateBean) {
                viewModelScope.launch {
                    _updateEvent.emit(Result.success(data))
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _updateEvent.emit(Result.failure(Exception(msg)))
                }
            }
        })
    }

    fun betaUpdate() {
        MainRequest.betaUpdate(rxLife, object : RequestCallback<UpdateBean>() {
            override fun onSuccess(code: Int, data: UpdateBean) {
                viewModelScope.launch {
                    _betaUpdateEvent.emit(Result.success(data))
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _betaUpdateEvent.emit(Result.failure(Exception(msg)))
                }
            }
        })
    }

    fun getConfig() {
        MainRequest.getConfig(rxLife, object : RequestListener<ConfigBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: ConfigBean) {
                viewModelScope.launch {
                    _configState.value = Result.success(data)
                }
                val oldTheme = ConfigUtils.getInstance().theme
                ConfigUtils.getInstance().setConfig(data)
                val newTheme = ConfigUtils.getInstance().theme
                if (oldTheme != newTheme) {
                    viewModelScope.launch {
                        _themeFoundEvent.emit(Unit)
                    }
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _configState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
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
        mReadLaterExecutor.findLately(1,
            { data ->
                if (data.isNotEmpty()) {
                    viewModelScope.launch {
                        _readLaterEvent.emit(Result.success(data[0]))
                    }
                } else {
                    viewModelScope.launch {
                        _readLaterEvent.emit(Result.failure(Exception()))
                    }
                }
            },
            { viewModelScope.launch {
                _readLaterEvent.emit(Result.failure(Exception()))
            } }
        )
    }

}