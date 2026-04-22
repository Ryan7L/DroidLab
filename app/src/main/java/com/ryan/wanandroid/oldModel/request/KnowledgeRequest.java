package com.ryan.wanandroid.oldModel.request;

import androidx.annotation.IntRange;
import androidx.annotation.NonNull;

import com.google.gson.reflect.TypeToken;
import com.ryan.wanandroid.http.BaseRequest;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.http.WanApi;
import com.ryan.wanandroid.http.WanCache;
import com.ryan.wanandroid.oldModel.bean.PageBean;
import com.ryan.wanandroid.oldModel.model.ArticleBean;
import com.ryan.wanandroid.oldModel.model.ChapterBean;

import java.util.List;

import per.goweii.rxhttp.core.RxLife;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class KnowledgeRequest extends BaseRequest {

    public static void getKnowledgeListCache(@NonNull RequestListener<List<ChapterBean>> listener) {
        cacheList(WanCache.CacheKey.KNOWLEDGE_LIST,
                ChapterBean.class,
                listener);
    }

    public static void getKnowledgeList(RxLife rxLife, @NonNull RequestListener<List<ChapterBean>> listener) {
        cacheAndNetList(rxLife,
                WanApi.api().getKnowledgeList(),
                true,
                WanCache.CacheKey.KNOWLEDGE_LIST,
                ChapterBean.class,
                listener);
    }

    public static void getKnowledgeListCacheAndNet(RxLife rxLife, @NonNull RequestListener<List<ChapterBean>> listener) {
        cacheAndNetList(rxLife,
                WanApi.api().getKnowledgeList(),
                false,
                WanCache.CacheKey.KNOWLEDGE_LIST,
                ChapterBean.class,
                listener);
    }

    public static void getKnowledgeArticleListCache(int id, @IntRange(from = 0) int page, @NonNull RequestListener<PageBean<ArticleBean>> listener) {
        cacheBean(WanCache.CacheKey.CHAPTER_ARTICLE_LIST(id, page, 0),
                new TypeToken<PageBean<ArticleBean>>(){},
                listener);
    }

    public static void getKnowledgeArticleList(RxLife rxLife, boolean refresh, int id, @IntRange(from = 0) int page, @NonNull RequestListener<PageBean<ArticleBean>> listener) {
        if (page == 0) {
            cacheAndNetBean(rxLife,
                    WanApi.api().getChapterArticleList(page, id, 0),
                    refresh,
                    WanCache.CacheKey.CHAPTER_ARTICLE_LIST(id, page, 0),
                    new TypeToken<PageBean<ArticleBean>>(){},
                    listener);
        } else {
            rxLife.add(request(WanApi.api().getChapterArticleList(page, id, 0), listener));
        }
    }

}
