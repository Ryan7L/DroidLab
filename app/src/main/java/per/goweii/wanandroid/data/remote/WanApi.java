package per.goweii.wanandroid.data.remote;

import java.util.List;

import io.reactivex.Observable;
import per.goweii.rxhttp.request.Api;
import per.goweii.wanandroid.common.Constant;
import per.goweii.wanandroid.feature.main.model.JinrishiciBean;
import per.goweii.wanandroid.feature.main.model.RecommendBean;
import per.goweii.wanandroid.feature.main.model.UsefulWebBean;
import per.goweii.wanandroid.feature.main.model.WebArticleUrlRegexBean;
import retrofit2.http.GET;

/**
 * 过渡期遗留 RxHttp API（仅保留 Phase 6 前仍在使用的极少量接口）。
 */
public class WanApi extends Api {
    private static final String HEADER_USER_AGENT =
            "User-Agent: " + Constant.BROWSER_UA;

    public static ApiService api() {
        return api(ApiService.class);
    }

    public static class ApiConfig {
        public static final String BASE_URL = "https://wanandroid.com/";
    }

    public static class ApiCode {
        public static final int ERROR = 1000;

        public static final int SUCCESS = 0;

        public static final int FAILED_NO_CACHE = -9000;  //没有缓存

        public static final int FAILED_NOT_LOGIN = -1001; //请先登录
    }

    public interface ApiService {

        @GET("https://v2.jinrishici.com/token")
        Observable<WanResponse<String>> getJinrishiciToken();

        @GET("https://v2.jinrishici.com/sentence")
        Observable<WanResponse<JinrishiciBean>> getJinrishici(@retrofit2.http.Header("X-User-Token") String token);

        @GET("https://goweii/web/article.json")
        @retrofit2.http.Headers({HEADER_USER_AGENT})
        Observable<WanResponse<List<WebArticleUrlRegexBean>>> getWebArticleUrlRegex();

        @GET("https://goweii/advert/recommend.json")
        @retrofit2.http.Headers({HEADER_USER_AGENT})
        Observable<WanResponse<RecommendBean>> getRecommend();

        /**
         * 常用网站
         */
        @GET("friend/json")
        Observable<WanResponse<List<UsefulWebBean>>> getUsefulWebList();
    }

}
