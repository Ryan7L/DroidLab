package com.ryan.wanandroid.feature.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.repository.DevRepo
import com.ryan.dev.domain.model.DeveloperInfoMode
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AboutMeViewModel : BaseViewModel() {
    
    private val _developerState = MutableStateFlow<Result<DeveloperInfoMode>?>(null)
    
    val aboutMeState = _developerState.asStateFlow()
    
    fun getDeveloperInfo() {
        viewModelScope.launch {
            _developerState.value = DevRepo.getDeveloperInfo().map { it.toModel() }
        }
    }
    
    
}