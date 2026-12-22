package per.goweii.wanandroid.feature.login.view;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.login.model.UserEntity;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public interface LoginView extends BaseView {
    void loginSuccess(int code, UserEntity data, String username, String password, boolean isBiometric);

    void loginFailed(int code, String msg);
}
