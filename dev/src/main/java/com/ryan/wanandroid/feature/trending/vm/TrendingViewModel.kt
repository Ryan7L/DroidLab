package com.ryan.wanandroid.feature.trending.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.data.mapper.toModel
import com.ryan.wanandroid.data.repository.TrendingRepository
import com.ryan.wanandroid.domain.model.TrendingModel
import com.ryan.wanandroid.feature.trending.TrendingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TrendingUiState{
    data object Idle: TrendingUiState
    data class Success(val data: List<TrendingModel>): TrendingUiState
    data class Failure(val error: Throwable,val lastData: List<TrendingModel>?): TrendingUiState
}
class TrendingViewModel(private val repo: TrendingRepository) : BaseViewModel() {
    
    private val _trendingState = MutableStateFlow<TrendingUiState>(TrendingUiState.Idle)
    val trendingState = _trendingState.asStateFlow()
    

    fun getTrending(platform: String = TrendingPlatform.randomTechPlatform().code) {
        viewModelScope.launch {
            val result = repo.getTrending(platform).map { it.map { dto -> dto.toModel() } }
            
            // 取出"当前界面上正在展示的数据"，作为判断这次结果是否可信的参照物。
            // 只有当前状态确实是 Success 时才有意义取出 data；
            // 如果当前是 Idle（还没加载过）或 Failure（上次失败），curData 就是 null，
            // 表示"目前界面上没有一份可信赖的旧数据可以拿来对比"
            val curData = (_trendingState.value as? TrendingUiState.Success)?.data
            
            result.onSuccess { data ->
                // 噪声判定：这次请求虽然成功了，但返回的是空列表，
                // 而且当前界面上已经有一份非空的旧数据在展示——
                // 这种情况大概率是接口偶发抖动返回的"假空"，而不是真实的"没有热点"，
                // 如果照单全收会导致用户正看着的内容突然被清空，体验很差，所以要过滤掉
                val isNoiseEmpty = data.isEmpty() && !curData.isNullOrEmpty()
                
                if (!isNoiseEmpty) {
                    // 不是噪声，说明这次结果值得信赖（要么本来就有内容，要么是首次加载/
                    // 之前确实也是空），正常把新状态发出去，触发 UI 更新
                    _trendingState.emit(TrendingUiState.Success(data))
                }
                // 如果判定为噪声，这里故意什么都不做——
                // 不 emit 任何新状态，相当于"假装这次请求没发生过"，
                // StateFlow 保持原值，UI 侧不会收到变化，继续展示上一次成功的内容
            }.onFailure { e ->
                // 请求失败时，把 curData（上一次成功展示的数据）一并放进 Failure 状态里，
                // 而不是只传一个异常对象；这样 UI 层判断"要不要显示错误占位页，
                // 还是保留旧内容只提示刷新失败"时，不需要反过来查 adapter 里有没有数据，
                // Failure 状态自己就带全了判断所需的信息，UI 只需要读取 lastData 即可
                _trendingState.emit(TrendingUiState.Failure(e, curData))
            }
        }
    }
    
}