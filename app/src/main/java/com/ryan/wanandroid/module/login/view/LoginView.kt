package com.ryan.wanandroid.module.login.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.login.model.UserEntity;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public interface LoginView extends BaseView {
    void loginSuccess(int code, UserEntity data, String username, String password, boolean isBiometric);

    void loginFailed(int code, String msg);
}
