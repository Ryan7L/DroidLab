package per.goweii.wanandroid.feature.navigation.view;

import java.util.List;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.navigation.model.NaviBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface NaviView extends BaseView {
    void getNaviListSuccess(int code, List<NaviBean> data);

    void getNaviListFail(int code, String msg);
}
