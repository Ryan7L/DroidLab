package com.ryan.wanandroid.module.mine.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.mine.model.UserInfoBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface MineView extends BaseView {
    void getUserInfoSuccess(int code, UserInfoBean coin);

    void getUserInfoFail(int code, String msg);

    void getMessageUnreadCountSuccess(int count);
}
