package com.ryan.wanandroid.http.request;

import androidx.annotation.IntRange;
import androidx.annotation.NonNull;

import com.google.gson.reflect.TypeToken;
import com.ryan.wanandroid.http.BaseRequest;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.http.WanApi;
import com.ryan.wanandroid.http.WanCache;
import com.ryan.wanandroid.model.dto.ArticleDto;
import com.ryan.wanandroid.model.dto.BookDto;
import com.ryan.wanandroid.model.dto.PageDto;

import java.util.List;

import per.goweii.rxhttp.core.RxLife;

public class BookRequest extends BaseRequest {
    public static void getBookList(RxLife rxLife, @NonNull RequestListener<List<BookDto>> listener) {
        cacheAndNetList(rxLife,
                WanApi.api().getBooks(),
                false,
                WanCache.CacheKey.BOOK_LIST,
                BookDto.class,
                listener);
    }

    public static void getBookChapterList(RxLife rxLife, int id, @IntRange(from = 0) int page, @NonNull RequestListener<PageDto<ArticleDto>> listener) {
        if (page == 0) {
            cacheAndNetBean(rxLife,
                    WanApi.api().getChapterArticleList(page, id, 1),
                    false,
                    WanCache.CacheKey.CHAPTER_ARTICLE_LIST(id, page, 1),
                    new TypeToken<>() {
                    },
                    listener);
        } else {
            rxLife.add(request(WanApi.api().getChapterArticleList(page, id, 1), listener));
        }
    }

}
