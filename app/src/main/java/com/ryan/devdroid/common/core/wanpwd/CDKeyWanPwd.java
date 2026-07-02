package com.ryan.devdroid.common.core.wanpwd;

import androidx.annotation.Nullable;

import com.ryan.devdroid.common.core.cdkey.CDKeyUtils;
import com.ryan.devdroid.common.utils.ResUtils;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.common.toast.ToastMaker;
import com.ryan.wanandroid.utils.UserUtils;

/**
 * @author CuiZhen
 * @date 2020/1/1
 * GitHub: https://github.com/goweii
 */
public class CDKeyWanPwd implements IWanPwd {

    private final Runnable mRunnable;

    public CDKeyWanPwd(String content) {
        mRunnable = new Runnable() {
            @Override
            public void run() {
                if (!UserUtils.getInstance().isLogin()) {
                    ToastMaker.showShort(ResUtils.INSTANCE.getString(R.string.please_sign_in_first));
                    return;
                }
                int id = UserUtils.getInstance().getWanId();
                if (CDKeyUtils.getInstance().check(String.valueOf(id), content)) {
                    CDKeyUtils.getInstance().set(content);
                    ToastMaker.showShort(ResUtils.INSTANCE.getString(R.string.the_activation_was_successful));
                } else {
                    ToastMaker.showShort(ResUtils.INSTANCE.getString(R.string.the_activation_code_is_invalid));
                }
            }
        };
    }

    @Nullable
    @Override
    public Runnable getRunnable() {
        return mRunnable;
    }

    @Override
    public String getShowText() {
        return ResUtils.INSTANCE.getString(R.string.you_ve_found_an_activation_code);
    }

    @Override
    public String getBtnText() {
        return ResUtils.INSTANCE.getString(R.string.activate);
    }
}
