package per.goweii.wanandroid.utils;

import android.content.Context;
import android.text.TextUtils;

import com.google.gson.Gson;

import per.goweii.wanandroid.core.util.SPUtils;
import per.goweii.wanandroid.feature.login.activity.AuthActivity;
import per.goweii.wanandroid.feature.login.model.UserEntity;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public class UserUtils {

    private static final String KEY_LOGIN_USER_ENTITY = "KEY_LOGIN_USER_ENTITY";

    private UserEntity mUserEntity = null;

    private static class Holder {
        private static final UserUtils INSTANCE = new UserUtils();
    }

    public static UserUtils getInstance() {
        return Holder.INSTANCE;
    }

    private UserUtils() {
        getLoginUser();
    }

    public UserEntity getLoginUser() {
        if (mUserEntity == null) {
            String json = SPUtils.getInstance().get(KEY_LOGIN_USER_ENTITY, "");
            if (!TextUtils.isEmpty(json)) {
                try {
                    mUserEntity = new Gson().fromJson(json, UserEntity.class);
                } catch (Exception ignore) {
                }
            }
        }
        return mUserEntity;
    }

    /**
     * 过渡期从新架构 [per.goweii.refactory.auth.AuthManager] 同步基础登录信息，供尚未迁移的旧页读取。
     */
    public void syncLogin(int wanId, String username, String email) {
        UserEntity existing = getLoginUser();
        boolean sameUser = existing != null && existing.getWanid() == wanId;
        mUserEntity = new UserEntity(
                email,
                username,
                wanId,
                sameUser ? existing.getSex() : 0,
                sameUser ? existing.getSignature() : null,
                sameUser ? existing.getAvatar() : null,
                sameUser ? existing.getCover() : null
        );
        SPUtils.getInstance().save(KEY_LOGIN_USER_ENTITY, new Gson().toJson(mUserEntity));
    }

    public void logout() {
        mUserEntity = null;
        SPUtils.getInstance().clear();
    }

    public void update(UserEntity userEntity) {
        mUserEntity = userEntity;
        SPUtils.getInstance().save(KEY_LOGIN_USER_ENTITY, new Gson().toJson(userEntity));
    }

    public boolean isLogin() {
        UserEntity loginBean = getLoginUser();
        if (loginBean == null) {
            return false;
        }
        return loginBean.getWanid() > 0;
    }

    public int getWanId() {
        UserEntity loginBean = getLoginUser();
        if (loginBean == null) {
            return 0;
        }
        return loginBean.getWanid();
    }

    public boolean doIfLogin(Context context) {
        if (isLogin()) {
            return true;
        } else {
            AuthActivity.startQuickLogin(context);
            return false;
        }
    }

}
