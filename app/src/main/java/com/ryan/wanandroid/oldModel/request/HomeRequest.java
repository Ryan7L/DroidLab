package com.ryan.wanandroid.oldModel.request;

import androidx.annotation.IntRange;
import androidx.annotation.NonNull;

import com.google.gson.reflect.TypeToken;
import com.ryan.wanandroid.http.BaseRequest;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.http.WanApi;
import com.ryan.wanandroid.http.WanCache;
import com.ryan.wanandroid.model.dto.PageDto;
import com.ryan.wanandroid.oldModel.model.ArticleModel;
import com.ryan.wanandroid.model.dto.OfficialBannerDto;
import com.ryan.wanandroid.oldModel.bean.HotKeyBean;

import java.util.List;

import per.goweii.rxhttp.core.RxLife;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class HomeRequest extends BaseRequest {

    public static void getBanner(RxLife rxLife, @NonNull RequestListener<List<OfficialBannerDto>> listener) {
        cacheAndNetList(rxLife,
                WanApi.api().getBanner(),
                WanCache.CacheKey.BANNER,
                OfficialBannerDto.class,
                listener);
    }

    public static void getArticleList(RxLife rxLife, boolean refresh, @IntRange(from = 0) int page, @NonNull RequestListener<PageDto<ArticleModel>> listener) {
        if (page == 0) {
            cacheAndNetBean(rxLife,
                    WanApi.api().getArticleList(page),
                    refresh,
                    WanCache.CacheKey.ARTICLE_LIST(page),
                    new TypeToken<PageDto<ArticleModel>>(){},
                    listener);
        } else {
            rxLife.add(request(WanApi.api().getArticleList(page), listener));
        }
    }

    public static void getTopArticleList(RxLife rxLife, boolean refresh, @NonNull RequestListener<List<ArticleModel>> listener) {
        cacheAndNetList(rxLife,
                WanApi.api().getTopArticleList(),
                refresh,
                WanCache.CacheKey.TOP_ARTICLE_LIST,
                ArticleModel.class,
                listener);
    }

    public static void getHotKeyList(RxLife rxLife, @NonNull RequestListener<List<HotKeyBean>> listener) {
        cacheAndNetList(rxLife,
                WanApi.api().getHotKeyList(),
                WanCache.CacheKey.HOT_KEY_LIST,
                HotKeyBean.class,
                listener);
    }

    public static void search(RxLife rxLife, @IntRange(from = 0) int page, String key, @NonNull RequestListener<PageDto<ArticleModel>> listener) {
        rxLife.add(request(WanApi.api().search(page, key), listener));
    }

}
