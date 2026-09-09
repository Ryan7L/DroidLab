package com.ryan.wanandroid.common.utils

import android.util.Log
import com.ryan.wanandroid.data.remote.api.ApiManager
import com.ryan.wanandroid.data.remote.dto.BannerRepository
import com.ryan.wanandroid.domain.model.BannerModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 只做两件事：
 * 1. 请求 banner 数据；
 * 2. 把结果（成功列表 / 空列表）暴露成 StateFlow 给各界面订阅。
 *
 * 失败或没有数据时，统一暴露空列表，UI 侧只需要判断 isEmpty() 来决定是否隐藏 banner 区域，
 * 不需要关心具体是"请求失败"还是"后端就是没配置 banner"。
 */
object BannerManager {
    
    
    var isLoaded = false
        private set
    private val bannerRepository = BannerRepository(
        ApiManager.developerApi, ApiManager.wanApi
    )
    
    private val _homeBanners = MutableStateFlow<List<BannerModel>>(emptyList())
    val homeBanners: StateFlow<List<BannerModel>> = _homeBanners.asStateFlow()
    
    private val _footerBanner = MutableStateFlow<BannerModel?>(null)
    val footerBanner: StateFlow<BannerModel?> = _footerBanner.asStateFlow()
    
    suspend fun fetchBanner() = bannerRepository.getBanner().onSuccess { list ->
        _homeBanners.value = list.filter { !it.isFooter }
        _footerBanner.value = list.firstOrNull { it.isFooter }
    }.onFailure {
        // 失败时两个都清空，避免界面残留上一次的旧数据
        Log.d("TAG", "fetchBanner: ${it.message}")
        _homeBanners.value = emptyList()
        _footerBanner.value = null
    }.also {
        isLoaded = true
    }
    
    /** 直接拿当前已缓存的 home banner 列表（不触发网络请求） */
    fun getHomeBanners(): List<BannerModel> = if (isLoaded) _homeBanners.value else emptyList()
    
    /** 直接拿当前已缓存的 footer banner（不触发网络请求） */
    fun getFooterBanner(): BannerModel? = if (isLoaded) _footerBanner.value else null
}