package com.ryan.wanandroid.oldModel.request;

import androidx.annotation.NonNull;

import com.ryan.wanandroid.http.BaseRequest;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.http.WanApi;
import com.ryan.wanandroid.oldModel.model.LoginBean;

import io.reactivex.disposables.Disposable;

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
public class LoginRequest extends BaseRequest {

    public static Disposable login(String userName, String password, @NonNull RequestListener<LoginBean> listener) {
        return request(WanApi.api().login(userName, password), listener);
    }

    public static Disposable register(String userName, String password, String repassword, @NonNull RequestListener<LoginBean> listener) {
        return request(WanApi.api().register(userName, password, repassword), listener);
    }
}
