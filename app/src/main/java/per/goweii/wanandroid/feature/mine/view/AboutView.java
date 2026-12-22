package per.goweii.wanandroid.feature.mine.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.main.model.UpdateBean;

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
public interface AboutView extends BaseView {
    void updateSuccess(int code, UpdateBean data, int updateType);

    void updateFailed(int code, String msg, int updateType);

    void betaUpdateSuccess(int code, UpdateBean data, int updateType);

    void betaUpdateFailed(int code, String msg, int updateType);
}
