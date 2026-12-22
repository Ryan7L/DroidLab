package per.goweii.wanandroid.feature.home.view;

import java.util.List;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.home.model.HotKeyBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface SearchHistoryView extends BaseView {
    void getHotKeyListSuccess(int code, List<HotKeyBean> data);

    void getHotKeyListFail(int code, String msg);
}
