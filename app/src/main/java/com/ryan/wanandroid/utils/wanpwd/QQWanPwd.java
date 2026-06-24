package com.ryan.wanandroid.utils.wanpwd;

import androidx.annotation.Nullable;

import com.ryan.devdroid.common.utils.AppContextHolder;
import com.ryan.devdroid.common.utils.ResUtils;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.utils.utils.AppInfoUtils;
import com.ryan.wanandroid.utils.utils.AppOpenUtils;

/**
 * @author CuiZhen
 * @date 2019/12/28
 * GitHub: https://github.com/goweii
 */
public class QQWanPwd implements IWanPwd {

    private final String content;

    public QQWanPwd(String content) {
        this.content = content;
    }

    @Nullable
    @Override
    public Runnable getRunnable() {
        return new Runnable() {
            @Override
            public void run() {
                if (AppInfoUtils.isAppInstalled(AppContextHolder.INSTANCE.getApplicationContext(), AppInfoUtils.PackageName.QQ)) {
                    AppOpenUtils.openQQChat(AppContextHolder.INSTANCE.getApplicationContext(), getQQ());
                }
            }
        };
    }

    @Override
    public String getShowText() {
        return String.format(ResUtils.INSTANCE.getString(R.string.you_have_found_a_qq_number), getQQ());
    }

    @Override
    public String getBtnText() {
        return ResUtils.INSTANCE.getString(R.string.add_friends);
    }

    private String getQQ() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c >= '0' && c <= '9') {
                s.append(c);
            }
        }
        return s.toString();
    }
}
