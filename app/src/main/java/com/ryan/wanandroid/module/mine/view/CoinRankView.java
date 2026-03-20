package com.ryan.wanandroid.module.mine.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.mine.model.CoinRankBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface CoinRankView extends BaseView {
    void getCoinRankListSuccess(int code, CoinRankBean data);

    void getCoinRankListFail(int code, String msg);
}
