package com.ryan.wanandroid.module.login.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.login.model.UserEntity;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public interface RegisterView extends BaseView {
    void registerSuccess(int code, UserEntity data, String username, String password);

    void registerFailed(int code, String msg);
}
