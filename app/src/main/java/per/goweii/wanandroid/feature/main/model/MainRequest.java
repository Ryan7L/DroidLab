package per.goweii.wanandroid.feature.main.model;

import androidx.annotation.NonNull;

import per.goweii.rxhttp.core.RxLife;
import per.goweii.wanandroid.data.remote.BaseRequest;
import per.goweii.wanandroid.data.remote.RequestCallback;
import per.goweii.wanandroid.data.remote.RequestListener;
import per.goweii.wanandroid.data.remote.WanApi;
import per.goweii.wanandroid.data.remote.WanCache;

/**
 * 过渡期遗留请求封装（仅保留 Phase 6 前仍在使用的 RecommendManager 与 ShiciRefreshHeader 调用）。
 */
public class MainRequest extends BaseRequest {

    public static void getRecommend(RxLife rxLife, @NonNull RequestListener<RecommendBean> listener) {
        rxLife.add(request(WanApi.api().getRecommend(), listener));
    }

    public static void getJinrishici(RxLife rxLife, @NonNull RequestListener<JinrishiciBean> listener) {
        cacheOrNetBean(rxLife,
                WanApi.api().getJinrishiciToken(),
                WanCache.CacheKey.JINRISHICI_TOKEN,
                String.class,
                new RequestCallback<String>() {
                    @Override
                    public void onSuccess(int code, String data) {
                        rxLife.add(request(WanApi.api().getJinrishici(data), listener));
                    }

                    @Override
                    public void onFailed(int code, String msg) {
                        listener.onFailed(code, msg);
                    }
                });
    }
}
