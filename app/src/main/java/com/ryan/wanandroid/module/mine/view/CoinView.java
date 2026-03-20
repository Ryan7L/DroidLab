package com.ryan.wanandroid.module.mine.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.mine.model.CoinRecordBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface CoinView extends BaseView {
    void getCoinSuccess(int code, int coin);

    void getCoinFail(int code, String msg);

    void getCoinRecordListSuccess(int code, CoinRecordBean data);

    void getCoinRecordListFail(int code, String msg);
}
