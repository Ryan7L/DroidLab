package com.ryan.devdroid.core.glide.progress;

import android.content.Context;

import androidx.annotation.NonNull;

import com.bumptech.glide.Glide;
import com.bumptech.glide.Registry;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.module.AppGlideModule;
import com.ryan.wanandroid.utils.utils.LogUtils;

import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * 描述：
 *
 * @author Cuizhen
 * @date 2018/9/17
 */
@GlideModule
public class ProgressAppGlideModule extends AppGlideModule {

    @Override
    public void registerComponents(@NonNull Context context, @NonNull Glide glide, @NonNull Registry registry) {
        registry.replace(GlideUrl.class, InputStream.class, new OkHttpUrlLoader.Factory(getOkHttpClient()));
        LogUtils.d("ProgressAppGlideModule", "registerComponents down");
    }

    @Override
    public boolean isManifestParsingEnabled() {
        return false;
    }

    private static OkHttpClient getOkHttpClient() {
        LogUtils.d("ProgressAppGlideModule", "getOkHttpClient");
        TrustManager[] trustAllCerts = new TrustManager[]{new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] chain, String authType) {
            }

            public void checkServerTrusted(X509Certificate[] chain, String authType) {
            }

            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[]{};
            }
        }};
        SSLContext sslContext = null;
        try {

            sslContext  = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAllCerts, new SecureRandom());
        } catch (Exception e) {
            e.printStackTrace();
        }

        X509TrustManager trustManager = (X509TrustManager) trustAllCerts[0];

        OkHttpClient client = new OkHttpClient.Builder().sslSocketFactory(sslContext.getSocketFactory(), trustManager) // ✅ 必须两个参数
                .hostnameVerifier((hostname, session) -> true).addInterceptor(new ProgressInterceptor())
                .addInterceptor(new DomainReplaceInterceptor()).build();
        LogUtils.d("ProgressAppGlideModule", "getOkHttpClient down");
        return client;
    }

    static class DomainReplaceInterceptor implements Interceptor {

        @Override
        public Response intercept(Chain chain) throws IOException {
            Request request = chain.request();
            HttpUrl oldUrl = request.url();

            // 判断域名
            if ("www.wanandroid.com".equals(oldUrl.host())) {

                HttpUrl newUrl = oldUrl.newBuilder()
                        .host("wanandroid.com")
                        .build();

                request = request.newBuilder()
                        .url(newUrl)
                        .build();
            }

            return chain.proceed(request);
        }
    }
}
