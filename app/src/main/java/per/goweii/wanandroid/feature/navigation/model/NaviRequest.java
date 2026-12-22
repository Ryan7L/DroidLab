package per.goweii.wanandroid.feature.navigation.model;

import androidx.annotation.NonNull;

import java.util.List;

import per.goweii.rxhttp.core.RxLife;
import per.goweii.wanandroid.data.remote.BaseRequest;
import per.goweii.wanandroid.data.remote.RequestListener;
import per.goweii.wanandroid.data.remote.WanApi;
import per.goweii.wanandroid.data.remote.WanCache;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class NaviRequest extends BaseRequest {

    public static void getNaviListCache(@NonNull RequestListener<List<NaviBean>> listener) {
        cacheList(WanCache.CacheKey.NAVI_LIST,
                NaviBean.class,
                listener);
    }

    public static void getNaviList(RxLife rxLife, @NonNull RequestListener<List<NaviBean>> listener) {
        cacheAndNetList(rxLife,
                WanApi.api().getNaviList(),
                true,
                WanCache.CacheKey.NAVI_LIST,
                NaviBean.class,
                listener);
    }

}
