package per.goweii.wanandroid.feature.mine.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.mine.model.AboutMeBean;

/**
 * @author CuiZhen
 * @date 2019/5/23
 * GitHub: https://github.com/goweii
 */
public interface AboutMeView extends BaseView {
    void getAboutMeSuccess(int code, AboutMeBean data);

    void getAboutMeFailed(int code, String msg);
}
