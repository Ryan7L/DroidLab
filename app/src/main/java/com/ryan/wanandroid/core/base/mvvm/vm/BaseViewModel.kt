package com.ryan.wanandroid.core.base.mvvm.vm

import androidx.lifecycle.ViewModel
import com.ryan.wanandroid.core.base.mvvm.LoadingState
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import per.goweii.rxhttp.core.RxLife

open class BaseViewModel : ViewModel() {

    protected var rxLife: RxLife? = RxLife.create()

    override fun onCleared() {
        super.onCleared()
        rxLife?.destroy()
        rxLife = null
    }


    fun addToRxLife(disposable: Disposable) {
        rxLife?.add(disposable)
    }

    private val _loadingState = MutableStateFlow<LoadingState>(LoadingState.Clear)

    val loadingState = _loadingState.asStateFlow()

    fun showLoadingDialog() {
        _loadingState.value = LoadingState.Dialog(true)
    }

    fun dismissLoadingDialog() {
        _loadingState.value = LoadingState.Dialog(false)
    }

    fun showLoadingBar() {
        _loadingState.value = LoadingState.Bar(true)
    }

    fun dismissLoadingBar() {
        _loadingState.value = LoadingState.Bar(false)
    }

    fun clearLoading() {
        _loadingState.value = LoadingState.Clear
    }

}