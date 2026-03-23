package com.ryan.wanandroid.module.home.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.main.model.UserPageBean;

/**
 * @author CuiZhen
 * @date 2019/10/3
 * GitHub: https://github.com/goweii
 */
public interface UserPageView extends BaseView {
    void getUserPageSuccess(int code, UserPageBean data);

    void getUserPageFailed(int code, String msg);
}
