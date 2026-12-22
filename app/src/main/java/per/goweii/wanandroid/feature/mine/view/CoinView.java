package per.goweii.wanandroid.feature.mine.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.mine.model.CoinRecordBean;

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
