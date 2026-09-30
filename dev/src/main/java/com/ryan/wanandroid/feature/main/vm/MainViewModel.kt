package com.ryan.wanandroid.feature.main.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.common.base.BaseViewModel
import com.ryan.dev.common.base.eventSource
import com.ryan.dev.common.base.stateSource
import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.repository.DevRepo
import com.ryan.dev.domain.model.AdvertModel
import com.ryan.dev.domain.model.AppVersionModel
import com.ryan.dev.domain.model.HomeConfigModel
import com.ryan.wanandroid.data.local.WanDb
import com.ryan.wanandroid.data.mapper.toModel
import com.ryan.wanandroid.data.repository.BookmarkRepository
import com.ryan.wanandroid.domain.model.BookmarkModel
import kotlinx.coroutines.launch

/**
 * MainActivity 的 ViewModel。
 *
 * 流的选型见 `com.ryan.dev.common.base.flow-selection.md`：
 * - 一次性动作（弹窗、检查结果）→ [eventSource]
 * - 可恢复状态（配置、开关）→ [stateSource]
 */
class MainViewModel : BaseViewModel() {

    // ------------------------- 一次性事件 -------------------------

    val appVersionEvent = eventSource<Result<AppVersionModel>>()
    val appVersionBetaEvent = eventSource<Result<AppVersionModel>>()
    val adEvent = eventSource<Result<AdvertModel>>()
    val readLaterEvent = eventSource<Result<BookmarkModel>>()

    // ------------------------- 可恢复状态 -------------------------

    val homeConfigState = stateSource<Result<HomeConfigModel>?>(null)
    val grayConfigState = stateSource<Result<Boolean>?>(null)

    private val bookmarkRepo = BookmarkRepository(WanDb.db().bookmarkDao())

    fun update() {
        viewModelScope.launch {
            appVersionEvent.send(DevRepo.getAppVersion().map { it.toModel() })
        }
    }

    fun betaUpdate() {
        viewModelScope.launch {
            appVersionBetaEvent.send(DevRepo.getBetaAppVersion().map { it.toModel() })
        }
    }

    fun getHomePageConfig() {
        viewModelScope.launch {
            homeConfigState.set(DevRepo.getHomePageConfig().map { it.toModel() })
        }
    }

    fun getGrayConfig() {
        viewModelScope.launch {
            grayConfigState.set(DevRepo.getGrayConfig().map { it.enable })
        }
    }

    fun getAdvert() {
        viewModelScope.launch {
            adEvent.send(DevRepo.getAdvert().map { it.toModel() })
        }
    }

    fun getReadLaterArticle() {
        viewModelScope.launch {
            val result = bookmarkRepo.getLatest(1)
                .mapCatching { list ->
                    list.firstOrNull()?.toModel() ?: throw NoSuchElementException("没有稍后再读")
                }
            readLaterEvent.send(result)
        }
    }
}
