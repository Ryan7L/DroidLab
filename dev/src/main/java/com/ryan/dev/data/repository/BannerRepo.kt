package com.ryan.dev.data.repository

import com.ryan.dev.common.base.BaseRepository
import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.mapper.toModelList
import com.ryan.dev.data.remote.api.ApiManager
import com.ryan.dev.data.remote.dto.devdto.RecommendDto
import com.ryan.dev.data.remote.dto.wandto.BannerDto
import com.ryan.dev.data.remote.response.toWanResponse
import com.ryan.dev.domain.model.BannerModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

object BannerRepo : BaseRepository() {
    private suspend fun getDeveloperBanner() = execute {
        ApiManager.developerApi.getRecommends().toWanResponse()
    }
    
    private suspend fun getWanBanner() = execute {
        ApiManager.wanApi.getBanners()
    }
    
    /**
     * 并发获取两个来源的 banner，统一转换成 BannerModel 后合并成一份列表。
     * - 只要有一个来源成功，返回 Result.success(合并后的列表)。
     * - 两个来源都失败时，返回 Result.failure。
     */
    suspend fun getBanner(): Result<List<BannerModel>> = coroutineScope {
        val wanDeferred = async { getWanBanner() }
        val devDeferred = async { getDeveloperBanner() }
        
        mergeBannerResults(wanDeferred.await(), devDeferred.await())
    }
    
    /**
     * 合并两个来源的结果：任一成功即合并进列表；两者都失败则整体失败。
     * 拆成独立方法，方便单独写单元测试覆盖"部分失败/全部失败"的分支，
     * 不需要每次都通过协程 + 网络层触发。
     */
    private fun mergeBannerResults(
        wanResult: Result<List<BannerDto>>, devResult: Result<RecommendDto>
    ): Result<List<BannerModel>> {
        if (wanResult.isFailure && devResult.isFailure) {
            return Result.failure(
                BothBannerFailedException(
                    wanResult.exceptionOrNull()!!, devResult.exceptionOrNull()!!
                )
            )
        }
        
        val bannerList = buildList {
            // dev banner 放前面
            devResult.getOrNull()?.let { addAll(it.toModelList()) }
            // wan banner 放后面
            wanResult.getOrNull()?.let { addAll(it.map { d -> d.toModel() }) }
        }
        
        return Result.success(bannerList)
    }
}

/**
 * wan 与 developer 两个 banner 数据源均获取失败时抛出，携带双方的原始异常方便排查。
 */
class BothBannerFailedException(
    wanException: Throwable, devException: Throwable
) : Exception("两个 banner 数据源均获取失败: wan=${wanException.message}, dev=${devException.message}")