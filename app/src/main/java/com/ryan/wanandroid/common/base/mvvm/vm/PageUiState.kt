package com.ryan.wanandroid.common.base.mvvm.vm

sealed interface PageUiState {
    
    data object Idle: PageUiState
    
    sealed class Loading(val type: UiState.Loading.Type): PageUiState
    
    sealed interface Refresh: PageUiState{
        data object Refreshing: Refresh
        data object Success: Refresh
        data class Failure(val error: Throwable,val msg: String? = null): Refresh
    }
    sealed interface LoadMore: PageUiState{
        data object Loading: LoadMore
        data object Success: LoadMore
        data class Failure(val error: Throwable,val msg: String? = null): Refresh
    }
}