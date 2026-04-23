package com.ryan.wanandroid.utils

import androidx.annotation.Nullable
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.request.MainRequest
import com.ryan.wanandroid.model.dto.DeveloperBannerDto
import com.ryan.wanandroid.model.mapper.toModels
import com.ryan.wanandroid.model.model.BannerModel
import per.goweii.rxhttp.core.RxLife
import per.goweii.rxhttp.request.exception.ExceptionHandle

class RecommendManager private constructor() {

    private val mRxLife: RxLife = RxLife.create()

    @Volatile private var mLoading = false
    @Volatile private var bannerModel: List<BannerModel>? = null

    private val mCallbacks = mutableListOf<Callback>()

    @Synchronized
    fun getBannerList(): List<BannerModel>? {
        load()
        return bannerModel
    }

    @Synchronized
    fun getBannerList(callback: Callback) {
        if (mLoading) {
            mCallbacks.add(callback)
        } else {
            if (bannerModel != null) {
                callback.onResult(bannerModel)
            } else {
                mCallbacks.add(callback)
                load()
            }
        }
    }

    @Synchronized
    fun load() {
        if (mLoading) return
        mLoading = true
        MainRequest.getRecommend(mRxLife, object : RequestListener<DeveloperBannerDto> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: DeveloperBannerDto) {
                bannerModel = data.toModels()
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                mLoading = false
                if (mCallbacks.isNotEmpty()) {
                    for (callback in mCallbacks) {
                        callback.onResult(bannerModel)
                    }
                }
            }
        })
    }

    fun interface Callback {
        fun onResult(@Nullable bean: List<BannerModel>?)
    }

    companion object {
        @Volatile private var sInstance: RecommendManager? = null

        @JvmStatic
        fun getInstance(): RecommendManager =
            sInstance ?: synchronized(RecommendManager::class.java) {
                sInstance ?: RecommendManager().also { sInstance = it }
            }
    }
}