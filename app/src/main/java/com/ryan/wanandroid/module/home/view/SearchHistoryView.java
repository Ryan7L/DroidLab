package com.ryan.wanandroid.module.home.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.home.model.HotKeyBean;

import java.util.List;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface SearchHistoryView extends BaseView {
    void getHotKeyListSuccess(int code, List<HotKeyBean> data);

    void getHotKeyListFail(int code, String msg);
}
