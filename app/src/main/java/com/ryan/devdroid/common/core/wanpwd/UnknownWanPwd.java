package com.ryan.devdroid.common.core.wanpwd;

import androidx.annotation.Nullable;

import com.ryan.devdroid.common.core.router.RouterMap;
import com.ryan.devdroid.common.utils.ResUtils;
import com.ryan.wanandroid.R;

/**
 * @author CuiZhen
 * @date 2019/12/28
 * GitHub: https://github.com/goweii
 */
public class UnknownWanPwd implements IWanPwd {
    @Nullable
    @Override
    public Runnable getRunnable() {
        return new Runnable() {
            @Override
            public void run() {
                RouterMap.SETTING.navigation();
            }
        };
    }

    @Override
    public String getShowText() {
        return ResUtils.INSTANCE.getString(R.string.you_ve_discovered_a_mysterious_password);
    }

    @Override
    public String getBtnText() {
        return ResUtils.INSTANCE.getString(R.string.go_to_update);
    }
}
