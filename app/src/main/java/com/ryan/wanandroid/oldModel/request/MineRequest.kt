package com.ryan.wanandroid.oldModel.request

import androidx.annotation.IntRange
import com.google.gson.reflect.TypeToken
import com.ryan.wanandroid.http.BaseRequest
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.model.dto.DeveloperInfoDto
import com.ryan.wanandroid.oldModel.bean.CoinInfoBean
import com.ryan.wanandroid.oldModel.bean.CoinRecordBean
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.oldModel.model.CollectionLinkBean
import com.ryan.wanandroid.oldModel.bean.MessageBean
import com.ryan.wanandroid.oldModel.model.ArticleModel
import com.ryan.wanandroid.oldModel.model.UserInfoBean
import com.ryan.wanandroid.oldModel.model.UserPageBean
import io.reactivex.disposables.Disposable
import per.goweii.rxhttp.core.RxLife
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

object MineRequest : BaseRequest() {

    @JvmStatic
    fun getCollectArticleListCache(
        @IntRange(from = 0) page: Int,
        listener: RequestListener<PageDto<ArticleModel>>
    ) {
        cacheBean(WanCache.CacheKey.COLLECT_ARTICLE_LIST(page), object : TypeToken<PageDto<ArticleModel>>(){}, listener)
    }
    @JvmStatic
    fun getCollectArticleListNet(
        rxLife: RxLife,
        @IntRange(from = 0) page: Int,
        listener: RequestListener<PageDto<ArticleModel>>
    ) {
        rxLife.add(request(WanApi.api().getCollectArticleList(page), listener))
    }
    @JvmStatic
    fun getCollectArticleList(
        rxLife: RxLife,
        removeAndRefresh: Boolean,
        @IntRange(from = 0) page: Int,
        listener: RequestListener<PageDto<ArticleModel>>
    ) {
        if (page == 0) {
            cacheAndNetBean(
                rxLife,
                WanApi.api().getCollectArticleList(page),
                removeAndRefresh,
                WanCache.CacheKey.COLLECT_ARTICLE_LIST(page),
                object : TypeToken<PageDto<ArticleModel>>(){},
                listener
            )
        } else {
            rxLife.add(request(WanApi.api().getCollectArticleList(page), listener))
        }
    }
    @JvmStatic
    fun updateCollectArticleList(rxLife: RxLife, @IntRange(from = 0) page: Int) {
        netBean(
            rxLife,
            WanApi.api().getCollectArticleList(page),
            WanCache.CacheKey.COLLECT_ARTICLE_LIST(page),
            object : RequestListener<PageDto<ArticleModel>> {
                override fun onStart() {}
                override fun onSuccess(code: Int, data: PageDto<ArticleModel>) {}
                override fun onFailed(code: Int, msg: String) {}
                override fun onError(handle: ExceptionHandle) {}
                override fun onFinish() {}
            }
        )
    }
    @JvmStatic
    fun getCollectLinkListCache(listener: RequestListener<List<CollectionLinkBean>>) {
        cacheList(WanCache.CacheKey.COLLECT_LINK_LIST(), CollectionLinkBean::class.java, listener)
    }
    @JvmStatic
    fun getCollectLinkListNet(rxLife: RxLife, listener: RequestListener<List<CollectionLinkBean>>) {
        rxLife.add(request(WanApi.api().getCollectLinkList(), listener))
    }
    @JvmStatic
    fun getCollectLinkList(
        rxLife: RxLife,
        removeAndRefresh: Boolean,
        listener: RequestListener<List<CollectionLinkBean>>
    ) {
        cacheAndNetList(
            rxLife,
            WanApi.api().getCollectLinkList(),
            removeAndRefresh,
            WanCache.CacheKey.COLLECT_LINK_LIST(),
            CollectionLinkBean::class.java,
            listener
        )
    }
    @JvmStatic
    fun updateCollectLinkList(rxLife: RxLife) {
        netList(
            rxLife,
            WanApi.api().getCollectLinkList(),
            WanCache.CacheKey.COLLECT_LINK_LIST(),
            object : RequestListener<List<CollectionLinkBean>> {
                override fun onStart() {}
                override fun onSuccess(code: Int, data: List<CollectionLinkBean>) {}
                override fun onFailed(code: Int, msg: String) {}
                override fun onError(handle: ExceptionHandle) {}
                override fun onFinish() {}
            }
        )
    }
    @JvmStatic
    fun updateCollectLink(
        id: Int,
        name: String,
        link: String,
        listener: RequestListener<CollectionLinkBean>
    ): Disposable = request(WanApi.api().updateCollectLink(id, name, link), listener)
    @JvmStatic
    fun logout(listener: RequestListener<BaseBean>): Disposable =
        request(WanApi.api().logout(), listener)
    @JvmStatic
    fun getAboutMe(rxLife: RxLife, listener: RequestListener<DeveloperInfoDto>) {
        cacheAndNetBean(
            rxLife,
            WanApi.api().getAboutMe(),
            WanCache.CacheKey.ABOUT_ME,
            DeveloperInfoDto::class.java,
            listener
        )
    }
    @JvmStatic
    fun getCoin(listener: RequestListener<Int>): Disposable =
        request(WanApi.api().getCoin(), listener)
    @JvmStatic
    fun getUserInfo(listener: RequestListener<UserInfoBean>): Disposable =
        request(WanApi.api().getUserInfo(), listener)
    @JvmStatic
    fun getMessageUnreadCount(listener: RequestListener<Int>): Disposable =
        request(WanApi.api().getMessageUnreadCount(), listener)
    @JvmStatic
    fun getMessageUnreadList(page: Int, listener: RequestListener<PageDto<MessageBean>>): Disposable =
        request(WanApi.api().getMessageUnreadList(page), listener)
    @JvmStatic
    fun getMessageReadList(page: Int, listener: RequestListener<PageDto<MessageBean>>): Disposable =
        request(WanApi.api().getMessageReadList(page), listener)
    @JvmStatic
    fun deleteMessage(id: Int, listener: RequestListener<Any>): Disposable =
        request(WanApi.api().deleteMessage(id), listener)
    @JvmStatic
    fun getCoinRecordList(page: Int, listener: RequestListener<PageDto<CoinRecordBean>>): Disposable =
        request(WanApi.api().getCoinRecordList(page), listener)
    @JvmStatic
    fun getCoinRankList(page: Int, listener: RequestListener<PageDto<CoinInfoBean>>): Disposable =
        request(WanApi.api().getCoinRankList(page), listener)
    @JvmStatic
    fun getMineShareArticleListCache(
        @IntRange(from = 1) page: Int,
        listener: RequestListener<PageDto<ArticleModel>>
    ) {
        cacheBean(WanCache.CacheKey.MINE_SHARE_ARTICLE_LIST(page), object : TypeToken<PageDto<ArticleModel>>(){}, listener)
    }
    @JvmStatic
    fun getMineShareArticleListNet(
        rxLife: RxLife,
        @IntRange(from = 1) page: Int,
        listener: RequestListener<UserPageBean>
    ) {
        rxLife.add(request(WanApi.api().getMineShareArticleList(page), listener))
    }
    @JvmStatic
    fun getMineShareArticleList(
        rxLife: RxLife,
        removeAndRefresh: Boolean,
        @IntRange(from = 1) page: Int,
        listener: RequestListener<UserPageBean>
    ) {
        if (page == 1) {
            cacheAndNetBean(
                rxLife,
                WanApi.api().getMineShareArticleList(page),
                removeAndRefresh,
                WanCache.CacheKey.MINE_SHARE_ARTICLE_LIST(page),
                UserPageBean::class.java,
                listener
            )
        } else {
            rxLife.add(request(WanApi.api().getMineShareArticleList(page), listener))
        }
    }
    @JvmStatic
    fun deleteMineShareArticle(id: Int, listener: RequestListener<BaseBean>): Disposable =
        request(WanApi.api().deleteMineShareArticle(id), listener)
}